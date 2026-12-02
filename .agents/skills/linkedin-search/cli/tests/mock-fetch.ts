// Keep CLI validation tests deterministic and avoid live LinkedIn requests.
globalThis.fetch = async () => new Response("");