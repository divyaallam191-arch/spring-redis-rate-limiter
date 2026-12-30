import http from 'k6/http';
import { check } from 'k6';

http.setResponseCallback(http.expectedStatuses(200, 429));

export const options = { vus: 50, duration: '30s' };

export default function () {
    const res = http.get('http://host.docker.internal:8080/api/orders',
        { headers: { 'X-API-Key': 'my-local-key' } });
    check(res, { 'allowed or limited': (r) => r.status === 200 || r.status === 429 });
}