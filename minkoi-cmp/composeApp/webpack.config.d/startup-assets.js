if (config.mode === 'production') {
    config.plugins.push({
        apply(compiler) {
            const plugin = 'MinkoiStartupAssets';
            compiler.hooks.thisCompilation.tap(plugin, compilation => {
                const { Compilation, sources } = compiler.webpack;
                compilation.hooks.processAssets.tap(
                    { name: plugin, stage: Compilation.PROCESS_ASSETS_STAGE_REPORT },
                    () => {
                        const entry = compilation.entrypoints.get('main');
                        if (!entry) throw new Error('Missing the main Webpack entrypoint');
                        // Kotlin and Skiko use asset URLs from the initial chunks.
                        // Assets belonging only to async chunks must not be preloaded.
                        const wasm = [...new Set([...entry.chunks].flatMap(chunk => [
                            ...chunk.files,
                            ...chunk.auxiliaryFiles,
                        ]))].filter(file => file.endsWith('.wasm')).sort();
                        if (!wasm.length) throw new Error('No Wasm assets found in the main Webpack entrypoint');
                        compilation.emitAsset('startup-wasm.txt', new sources.RawSource(wasm.join('\n') + '\n'));
                    },
                );
            });
        },
    });
}
