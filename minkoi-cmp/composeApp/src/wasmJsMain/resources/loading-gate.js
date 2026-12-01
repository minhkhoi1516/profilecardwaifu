"use strict";

const POW_DIFFICULTY_BITS = 13;
const POW_BATCH_SIZE = 256;
const POW_MIN_DISPLAY_MS = 1800;
const ESTIMATED_WASM_BYTES = 11_150_000;
const COMPOSE_ENTRY_SCRIPT = "./composeApp.js";

const STORAGE_RENDER_KEY = "minkoi_render_mode";
const STORAGE_MOTION_KEY = "minkoi_motion_profile";

function detectWasmGC() {
    if (typeof WebAssembly !== "object" || typeof WebAssembly.validate !== "function") {
        return false;
    }
    const gcProbe = new Uint8Array([0, 97, 115, 109, 1, 0, 0, 0, 1, 5, 1, 95, 1, 120, 0]);
    try {
        return WebAssembly.validate(gcProbe);
    } catch {
        return false;
    }
}

function readBootPreference(key, allowed, fallback) {
    try {
        const saved = window.localStorage.getItem(key);
        if (saved && allowed.includes(saved)) {
            return saved;
        }
    } catch {
        return fallback;
    }
    return fallback;
}

function writeBootPreference(key, value) {
    try {
        window.localStorage.setItem(key, value);
    } catch {
        return;
    }
}

class AmbientParticleField {
    constructor(canvas) {
        this.canvas = canvas;
        this.ctx = canvas.getContext("2d", { alpha: true });
        this.rafId = 0;
        this.running = false;
        this.particles = [];
        this.width = window.innerWidth;
        this.height = window.innerHeight;
        this.onResize = this.resize.bind(this);
        this.resize();
        this.seedParticles();
    }

    resize() {
        const dpr = Math.min(window.devicePixelRatio || 1, 2);
        this.width = window.innerWidth;
        this.height = window.innerHeight;
        this.canvas.width = Math.max(1, Math.floor(this.width * dpr));
        this.canvas.height = Math.max(1, Math.floor(this.height * dpr));
        if (this.ctx) {
            this.ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
        }
    }

    seedParticles() {
        const count = Math.min(72, Math.max(32, Math.floor((this.width * this.height) / 22000)));
        this.particles = [];
        for (let i = 0; i < count; i++) {
            this.particles.push({
                x: Math.random() * this.width,
                y: Math.random() * this.height,
                vx: (Math.random() - 0.5) * 0.45,
                vy: -0.25 - Math.random() * 0.65,
                radius: 1.2 + Math.random() * 2.8,
                phase: Math.random() * Math.PI * 2,
                hue: Math.random() > 0.42 ? 198 : 330
            });
        }
    }

    start() {
        if (this.running || !this.ctx) {
            return;
        }
        this.running = true;
        window.addEventListener("resize", this.onResize, { passive: true });
        const tick = (now) => {
            if (!this.running) {
                return;
            }
            this.draw(now * 0.001);
            this.rafId = window.requestAnimationFrame(tick);
        };
        this.rafId = window.requestAnimationFrame(tick);
    }

    draw(timeSec) {
        const ctx = this.ctx;
        ctx.clearRect(0, 0, this.width, this.height);
        for (let i = 0; i < this.particles.length; i++) {
            const p = this.particles[i];
            p.x += p.vx + Math.sin(timeSec + p.phase) * 0.18;
            p.y += p.vy;
            if (p.y < -12) {
                p.y = this.height + 12;
                p.x = Math.random() * this.width;
            }
            if (p.x < -12) {
                p.x = this.width + 12;
            } else if (p.x > this.width + 12) {
                p.x = -12;
            }
            const alpha = 0.25 + 0.5 * (0.5 + 0.5 * Math.sin(timeSec * 2.1 + p.phase));
            ctx.beginPath();
            ctx.arc(p.x, p.y, p.radius, 0, Math.PI * 2);
            ctx.fillStyle = `hsla(${p.hue}, 92%, 74%, ${alpha.toFixed(3)})`;
            ctx.fill();
        }
    }

    destroy() {
        this.running = false;
        if (this.rafId) {
            window.cancelAnimationFrame(this.rafId);
            this.rafId = 0;
        }
        window.removeEventListener("resize", this.onResize);
        if (this.ctx) {
            this.ctx.clearRect(0, 0, this.width, this.height);
        }
        this.particles = [];
    }
}

function countLeadingZeroBits(bytes) {
    let bits = 0;
    for (let i = 0; i < bytes.length; i++) {
        const b = bytes[i];
        if (b === 0) {
            bits += 8;
        } else {
            bits += Math.clz32(b) - 24;
            break;
        }
    }
    return bits;
}

function bytesToHex(bytes) {
    let out = "";
    for (let i = 0; i < bytes.length; i++) {
        out += bytes[i].toString(16).padStart(2, "0");
    }
    return out;
}

function generateChallengeSeed() {
    const raw = new Uint8Array(12);
    window.crypto.getRandomValues(raw);
    return `minkoi-${Date.now()}-${bytesToHex(raw)}`;
}

async function solveProofOfWork(challengeSeed, difficultyBits, onProgress) {
    const encoder = new TextEncoder();
    const startedAt = performance.now();
    let nonce = 0;
    let lastHashHex = "";

    while (true) {
        const batchPromises = [];
        for (let i = 0; i < POW_BATCH_SIZE; i++) {
            const currentNonce = nonce + i;
            const payload = encoder.encode(`${challengeSeed}:${currentNonce}`);
            batchPromises.push(
                window.crypto.subtle.digest("SHA-256", payload).then((buf) => ({
                    nonce: currentNonce,
                    bytes: new Uint8Array(buf)
                }))
            );
        }

        const results = await Promise.all(batchPromises);
        for (let i = 0; i < results.length; i++) {
            const item = results[i];
            const zeroBits = countLeadingZeroBits(item.bytes);
            if (zeroBits >= difficultyBits) {
                const rawElapsed = Math.max(1, Math.round(performance.now() - startedAt));
                if (rawElapsed < POW_MIN_DISPLAY_MS) {
                    await new Promise((resolve) => window.setTimeout(resolve, POW_MIN_DISPLAY_MS - rawElapsed));
                }
                const elapsedMs = Math.max(1, Math.round(performance.now() - startedAt));
                const hashHex = bytesToHex(item.bytes);
                onProgress({
                    nonce: item.nonce,
                    hashHex,
                    hashesPerSec: Math.round((item.nonce / rawElapsed) * 1000),
                    done: true
                });
                return {
                    challenge: challengeSeed,
                    nonce: item.nonce,
                    hash: hashHex,
                    difficultyBits,
                    elapsedMs
                };
            }
            if (i === results.length - 1) {
                lastHashHex = bytesToHex(item.bytes);
            }
        }

        nonce += POW_BATCH_SIZE;
        const elapsedSec = Math.max(0.05, (performance.now() - startedAt) / 1000);
        onProgress({
            nonce,
            hashHex: lastHashHex,
            hashesPerSec: Math.round(nonce / elapsedSec),
            done: false
        });

        await new Promise((resolve) => window.requestAnimationFrame(resolve));
    }
}

class SpringRescueSlider {
    constructor(trackEl, fillEl, thumbEl, hintEl, getMotionProfile, onVerified) {
        this.trackEl = trackEl;
        this.fillEl = fillEl;
        this.thumbEl = thumbEl;
        this.hintEl = hintEl;
        this.getMotionProfile = getMotionProfile;
        this.onVerified = onVerified;

        this.unlocked = false;
        this.verified = false;
        this.dragging = false;
        this.pointerId = null;
        this.startClientX = 0;
        this.startPos = 0;
        this.pos = 0;
        this.vel = 0;
        this.springRaf = 0;
        this.dragStartedAt = 0;
        this.samples = [];

        this.bindEvents();
    }

    enable() {
        this.unlocked = true;
    }

    getMaxTravelPx() {
        return Math.max(1, this.trackEl.clientWidth - this.thumbEl.offsetWidth - 8);
    }

    applyVisual() {
        const clamped = Math.max(0, Math.min(1, this.pos));
        const px = clamped * this.getMaxTravelPx();
        this.thumbEl.style.transform = `translate3d(${px.toFixed(2)}px, 0, 0)`;
        this.fillEl.style.width = `${(clamped * 100).toFixed(1)}%`;
        this.trackEl.setAttribute("aria-valuenow", String(Math.round(clamped * 100)));
    }

    stopSpring() {
        if (this.springRaf) {
            window.cancelAnimationFrame(this.springRaf);
            this.springRaf = 0;
        }
    }

    springTo(target) {
        this.stopSpring();
        const profile = this.getMotionProfile();
        const stiffness = profile === "coui" ? 210 : 420;
        const damping = profile === "coui" ? 18 : 34;
        let lastTime = performance.now();

        const step = (now) => {
            const dt = Math.min(0.032, Math.max(0.001, (now - lastTime) / 1000));
            lastTime = now;
            const force = -stiffness * (this.pos - target) - damping * this.vel;
            this.vel += force * dt;
            this.pos += this.vel * dt;
            this.applyVisual();

            if (Math.abs(this.pos - target) < 0.002 && Math.abs(this.vel) < 0.005) {
                this.pos = target;
                this.vel = 0;
                this.applyVisual();
                this.springRaf = 0;
                return;
            }
            this.springRaf = window.requestAnimationFrame(step);
        };
        this.springRaf = window.requestAnimationFrame(step);
    }

    verifyHumanDrag() {
        const durationMs = performance.now() - this.dragStartedAt;
        if (durationMs < 110 || this.samples.length < 4) {
            return false;
        }
        return true;
    }

    complete(signature) {
        this.verified = true;
        this.dragging = false;
        this.trackEl.classList.remove("is-dragging");
        this.trackEl.classList.add("is-verified");
        this.hintEl.textContent = "Đã giải cứu Waifu · Kết giới đã mở!";
        this.springTo(1);
        this.onVerified(signature);
    }

    bindEvents() {
        this.trackEl.addEventListener("pointerdown", (e) => {
            if (!this.unlocked || this.verified) {
                return;
            }
            this.stopSpring();
            this.dragging = true;
            this.pointerId = e.pointerId;
            this.startClientX = e.clientX;
            this.startPos = this.pos;
            this.dragStartedAt = performance.now();
            this.samples = [{ t: 0, x: e.clientX }];
            this.trackEl.classList.add("is-dragging");
            this.trackEl.setPointerCapture(e.pointerId);
        });

        this.trackEl.addEventListener("pointermove", (e) => {
            if (!this.dragging || e.pointerId !== this.pointerId) {
                return;
            }
            const dx = e.clientX - this.startClientX;
            this.pos = Math.max(0, Math.min(1, this.startPos + dx / this.getMaxTravelPx()));
            this.samples.push({
                t: Math.round(performance.now() - this.dragStartedAt),
                x: Math.round(e.clientX)
            });
            this.applyVisual();
        });

        const endDrag = (e) => {
            if (!this.dragging || e.pointerId !== this.pointerId) {
                return;
            }
            this.dragging = false;
            this.trackEl.classList.remove("is-dragging");
            if (this.trackEl.hasPointerCapture(e.pointerId)) {
                this.trackEl.releasePointerCapture(e.pointerId);
            }
            if (this.pos >= 0.96 && this.verifyHumanDrag()) {
                this.complete({
                    durationMs: Math.round(performance.now() - this.dragStartedAt),
                    sampleCount: this.samples.length
                });
            } else {
                this.hintEl.textContent = "Kéo trọn sang phải để giải cứu Waifu →";
                this.springTo(0);
            }
        };

        this.trackEl.addEventListener("pointerup", endDrag);
        this.trackEl.addEventListener("pointercancel", endDrag);

        this.trackEl.addEventListener("keydown", (e) => {
            if (!this.unlocked || this.verified) {
                return;
            }
            if (e.key === "ArrowRight") {
                e.preventDefault();
                this.pos = Math.min(1, this.pos + 0.2);
                this.applyVisual();
                if (this.pos >= 0.99) {
                    this.complete({ durationMs: 320, sampleCount: 5, keyboard: true });
                }
            }
        });
    }
}

function formatMegabytes(bytes) {
    return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function installWasmFetchProgressHook(onBytesUpdate) {
    const nativeFetch = window.fetch.bind(window);
    const trackedSizes = new Map();
    let totalLoadedBytes = 0;
    let totalExpectedBytes = 0;

    window.fetch = async function patchedFetch(input, init) {
        const url = typeof input === "string" ? input : (input && input.url ? input.url : "");
        const isRuntimeAsset = /\.(wasm|mjs|js)(\?|#|$)/i.test(url);
        const response = await nativeFetch(input, init);

        if (!isRuntimeAsset || !response.ok || !response.body) {
            return response;
        }

        const headerLen = Number(response.headers.get("content-length") || "0");
        if (headerLen > 0 && !trackedSizes.has(url)) {
            trackedSizes.set(url, headerLen);
            totalExpectedBytes += headerLen;
        }

        const reader = response.body.getReader();
        const stream = new ReadableStream({
            async pull(controller) {
                const { done, value } = await reader.read();
                if (done) {
                    controller.close();
                    return;
                }
                totalLoadedBytes += value.byteLength;
                const denom = Math.max(totalExpectedBytes, ESTIMATED_WASM_BYTES);
                onBytesUpdate(totalLoadedBytes, denom);
                controller.enqueue(value);
            },
            cancel(reason) {
                return reader.cancel(reason);
            }
        });

        return new Response(stream, {
            status: response.status,
            statusText: response.statusText,
            headers: response.headers
        });
    };

    return () => {
        window.fetch = nativeFetch;
    };
}

async function bootstrapGate() {
    const screenEl = document.getElementById("loading-screen");
    const composeRootEl = document.getElementById("compose-root");
    const particleCanvas = document.getElementById("particle-canvas");
    const wasmBadgeEl = document.getElementById("gate-wasm-badge");
    const speechEl = document.getElementById("gate-waifu-status");
    const powStateEl = document.getElementById("pow-state");
    const powNonceEl = document.getElementById("pow-nonce");
    const powRateEl = document.getElementById("pow-rate");
    const powDiffEl = document.getElementById("pow-difficulty");
    const powHashEl = document.getElementById("pow-hash");
    const rescuePanelEl = document.getElementById("rescue-panel");
    const rescueStateEl = document.getElementById("rescue-state");
    const rescueTrackEl = document.getElementById("rescue-track");
    const rescueFillEl = document.getElementById("rescue-fill");
    const rescueThumbEl = document.getElementById("rescue-thumb");
    const rescueHintEl = document.getElementById("rescue-hint");
    const progressLabelEl = document.getElementById("progress-label");
    const progressPercentEl = document.getElementById("progress-percent");
    const progressBarEl = document.getElementById("progress-bar");
    const progressBytesEl = document.getElementById("progress-bytes");
    const errorBoxEl = document.getElementById("gate-error-box");

    const bootConfig = {
        renderMode: readBootPreference(STORAGE_RENDER_KEY, ["glass", "blur"], "glass"),
        motionProfile: readBootPreference(STORAGE_MOTION_KEY, ["miuix", "coui"], "miuix")
    };
    window.__MINKOI_BOOT_CONFIG__ = bootConfig;

    const syncBootPrefUI = () => {
        document.documentElement.dataset.renderMode = bootConfig.renderMode;
        document.documentElement.dataset.motionProfile = bootConfig.motionProfile;
        document.querySelectorAll("[data-render]").forEach((btn) => {
            btn.classList.toggle("active", btn.getAttribute("data-render") === bootConfig.renderMode);
        });
        document.querySelectorAll("[data-motion]").forEach((btn) => {
            btn.classList.toggle("active", btn.getAttribute("data-motion") === bootConfig.motionProfile);
        });
    };
    syncBootPrefUI();

    document.querySelectorAll("[data-render]").forEach((btn) => {
        btn.addEventListener("click", () => {
            bootConfig.renderMode = btn.getAttribute("data-render");
            writeBootPreference(STORAGE_RENDER_KEY, bootConfig.renderMode);
            syncBootPrefUI();
        });
    });
    document.querySelectorAll("[data-motion]").forEach((btn) => {
        btn.addEventListener("click", () => {
            bootConfig.motionProfile = btn.getAttribute("data-motion");
            writeBootPreference(STORAGE_MOTION_KEY, bootConfig.motionProfile);
            syncBootPrefUI();
        });
    });

    const particles = new AmbientParticleField(particleCanvas);
    particles.start();

    const setProgress = (percent, label, detail) => {
        const p = Math.max(0, Math.min(100, Math.round(percent)));
        progressBarEl.style.width = `${p}%`;
        progressPercentEl.textContent = `${p}%`;
        if (label) {
            progressLabelEl.textContent = label;
        }
        if (detail) {
            progressBytesEl.textContent = detail;
        }
    };

    const hasWasmGC = detectWasmGC();
    if (!hasWasmGC) {
        wasmBadgeEl.textContent = "Thiếu WasmGC";
        wasmBadgeEl.classList.add("fail");
        errorBoxEl.hidden = false;
        errorBoxEl.textContent =
            "Trình duyệt này chưa hỗ trợ WebAssembly Garbage Collection (WasmGC). Hãy dùng Chrome/Edge 119+, Firefox 120+ hoặc Safari 18.2+ để chạy bản MINKOI Native Wasm.";
        powStateEl.textContent = "DỪNG";
        return;
    }
    wasmBadgeEl.textContent = "WasmGC Sẵn sàng";
    wasmBadgeEl.classList.add("ok");
    powDiffEl.textContent = `Độ khó: ${POW_DIFFICULTY_BITS} bit 0`;

    const challengeSeed = generateChallengeSeed();
    const expectedTries = Math.pow(2, POW_DIFFICULTY_BITS);
    const powProof = await solveProofOfWork(challengeSeed, POW_DIFFICULTY_BITS, (stat) => {
        powNonceEl.textContent = `Nonce: ${stat.nonce.toLocaleString("en-US")}`;
        powRateEl.textContent = `${stat.hashesPerSec.toLocaleString("en-US")} H/s`;
        powHashEl.textContent = stat.hashHex;
        const powPct = stat.done ? 30 : Math.min(28, (stat.nonce / expectedTries) * 28);
        setProgress(powPct, "Bước 1/3 · Đang giải bài toán SHA-256 Proof-of-Work...", `Đã kiểm tra ${stat.nonce.toLocaleString("en-US")} khóa`);
    });

    powStateEl.textContent = `ĐẠT (${(powProof.elapsedMs / 1000).toFixed(2)}s)`;
    powStateEl.classList.remove("running");
    powStateEl.classList.add("passed");
    speechEl.textContent = "Kết giới đã yếu đi! Kéo thanh trượt để giải cứu tớ!";

    rescuePanelEl.classList.remove("is-locked");
    rescueStateEl.textContent = "KÉO ĐỂ MỞ KHÓA";
    rescueStateEl.classList.remove("locked");
    rescueStateEl.classList.add("ready");
    setProgress(35, "Bước 2/3 · Kéo thanh trượt để xác thực người thật", `SHA-256 hoàn tất trong ${powProof.elapsedMs}ms`);

    const dragSignature = await new Promise((resolve) => {
        const slider = new SpringRescueSlider(
            rescueTrackEl,
            rescueFillEl,
            rescueThumbEl,
            rescueHintEl,
            () => bootConfig.motionProfile,
            resolve
        );
        slider.enable();
    });

    rescueStateEl.textContent = "ĐÃ XÁC THỰC";
    rescueStateEl.classList.remove("ready");
    rescueStateEl.classList.add("passed");
    speechEl.textContent = "Cảm ơn cậu! Đang triệu hồi thế giới Skiko WebAssembly...";

    const bootToken = {
        ...powProof,
        drag: dragSignature,
        issuedAt: Date.now()
    };
    window.__MINKOI_BOOT_TOKEN__ = bootToken;
    document.cookie = `minkoi_pow=${encodeURIComponent(`${bootToken.challenge}.${bootToken.nonce}.${bootToken.hash.slice(0, 16)}`)}; Path=/; Max-Age=1800; SameSite=Lax`;

    setProgress(40, "Bước 3/3 · Đang tải Skiko & Compose WebAssembly...", "Đang khởi tạo luồng tải...");
    const restoreFetch = installWasmFetchProgressHook((loaded, expected) => {
        const ratio = Math.min(1, loaded / expected);
        const totalPct = 40 + ratio * 56;
        setProgress(
            totalPct,
            "Bước 3/3 · Đang tải lõi đồ họa Skiko & Miuix Wasm...",
            `${formatMegabytes(loaded)} / ~${formatMegabytes(expected)}`
        );
    });

    window.__MINKOI_ON_APP_MOUNTED__ = () => {
        restoreFetch();
        setProgress(100, "Hoàn tất khởi động Native Wasm!", "Đang chuyển vào ứng dụng...");
        composeRootEl.classList.add("is-mounted");
        composeRootEl.removeAttribute("aria-hidden");
        screenEl.classList.add("is-leaving");
        window.setTimeout(() => {
            particles.destroy();
            screenEl.remove();
        }, 560);
    };

    const script = document.createElement("script");
    script.type = "application/javascript";
    script.src = COMPOSE_ENTRY_SCRIPT;
    script.onerror = () => {
        restoreFetch();
        errorBoxEl.hidden = false;
        errorBoxEl.textContent =
            "Không tìm thấy tệp composeApp.js. Hãy chạy ./gradlew :composeApp:wasmJsBrowserDistribution để biên dịch.";
        setProgress(40, "Chờ biên dịch composeApp.js", "Pre-Boot Gate Phase 1 đã vượt qua 100%");
    };
    document.body.appendChild(script);
}

bootstrapGate();
