import { isIP } from 'node:net';

function maskIp(address) {
    const family = isIP(address);
    if (family === 4) {
        return `${address.split('.').slice(0, 3).join('.')}.•`;
    }
    if (family !== 6 || address.includes('%')) return null;

    // Normalize IPv6, including addresses with an embedded IPv4 tail.
    const canonical = new URL(`http://[${address}]/`).hostname.slice(1, -1);
    const [left, right] = canonical.split('::');
    const prefix = left ? left.split(':') : [];
    if (right !== undefined) {
        const suffix = right ? right.split(':') : [];
        prefix.push(...Array(8 - prefix.length - suffix.length).fill('0'), ...suffix);
    }
    return `${prefix.slice(0, 3).join(':')}:•`;
}

export function GET(request) {
    const forwarded = request.headers.get('x-vercel-forwarded-for')
        ?? request.headers.get('x-forwarded-for')
        ?? '';
    const address = forwarded.split(',', 1)[0].trim();
    return Response.json({ maskedIp: maskIp(address) }, {
        headers: { 'Cache-Control': 'private, no-store' },
    });
}
