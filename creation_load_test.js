import http from 'k6/http';
import { check, sleep } from 'k6';
import { randomIntBetween, randomString } from 'https://jslib.k6.io/k6-utils/1.2.0/index.js';

export const options = {
    stages: [
        { duration: '1m', target: 50 },  // Steady ramp-up
        { duration: '3m', target: 150 }, // Heavy creation load
        { duration: '1m', target: 0 },
    ],
    thresholds: {
        http_req_duration: ['p(95)<400'], // Creations are heavier operations
        http_req_failed: ['rate<0.01'],
    },
};

const BASE_URL = 'http://localhost:8080';

export default function () {
    const ip = `${randomIntBetween(1, 254)}.${randomIntBetween(1, 254)}.${randomIntBetween(1, 254)}.${randomIntBetween(1, 254)}`;
    const apiKey = `stress-key-${randomString(10)}`;

    const payload = JSON.stringify({
        longUrl: `https://example.com/item/${randomString(12)}`,
        apiDevKey: apiKey,
        expiresInMinutes: 60
    });

    const params = {
        headers: {
            'Content-Type': 'application/json',
            'X-Forwarded-For': ip,
            'X-Api-Key': apiKey,
        },
    };

    const res = http.post(`${BASE_URL}/api/v1/shorten`, payload, params);

    check(res, {
        'status is 201': (r) => r.status === 201,
        'has shortUrl': (r) => JSON.parse(r.body).shortUrl !== undefined,
    });

    // Pacing for creation (slightly slower to avoid instant KGS exhaustion)
    sleep(0.2); 
}