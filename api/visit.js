import { isIP } from 'node:net';

export function GET(request) {
    const forwarded = request.headers.get('x-vercel-forwarded-for')
        ?? request.headers.get('x-forwarded-for')
        ?? '';
    const address = forwarded.split(',', 1)[0].trim();
    const ip = isIP(address) && !address.includes('%') ? address : null;
    return Response.json({ ip }, {
        headers: { 'Cache-Control': 'private, no-store' },
    });
}
