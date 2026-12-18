import { isIP } from 'node:net';

export function GET(request) {
    let ip = null;
    // Prefer Vercel's client address. An empty or malformed header must not
    // mask another valid address supplied by the reverse proxy.
    for (const name of ['x-vercel-forwarded-for', 'x-forwarded-for', 'x-real-ip']) {
        const address = request.headers.get(name)?.split(',', 1)[0].trim();
        if (address && isIP(address) && !address.includes('%')) {
            ip = address;
            break;
        }
    }
    return Response.json({ ip }, {
        headers: { 'Cache-Control': 'private, no-store' },
    });
}
