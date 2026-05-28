import http from 'k6/http';
import { check, sleep } from 'k6';
import { randomIntBetween, randomString } from 'https://jslib.k6.io/k6-utils/1.2.0/index.js';

export const options = {
    stages: [
        { duration: '10s', target: 10 }, // Reduced for debugging/seeing responses
        { duration: '1m',  target: 50 }, 
        { duration: '10s', target: 0 },
    ],
    thresholds: {
        http_req_duration: ['p(95)<150'],
        http_req_failed: ['rate<0.01'],
    },
};

const BASE_URL = 'http://localhost:8080';

export default function () {
    const ip = `${randomIntBetween(1, 254)}.${randomIntBetween(1, 254)}.0.1`;
    const apiKey = `debug-key-${randomString(5)}`;

    // 1. SETUP: Create a real URL
    const shortenRes = http.post(`${BASE_URL}/api/v1/shorten`, JSON.stringify({
        longUrl: `https://example.com/target/${randomString(8)}`,
        apiDevKey: apiKey
    }), { 
        headers: { 'Content-Type': 'application/json', 'X-Api-Key': apiKey } 
    });

    // LOGGING: Show the Shorten Response (Sampled)
    if (__ITER < 3 || Math.random() < 0.01) {
        console.log(`[POST] Status: ${shortenRes.status} | Response: ${shortenRes.body}`);
    }

    if (shortenRes.status === 201) {
        const body = JSON.parse(shortenRes.body);
        const code = body.shortUrl.split('/').pop();

        // 2. STRESS: Redirects
        for (let i = 0; i < 5; i++) { // Reduced loop count for clearer logging
            const res = http.get(`${BASE_URL}/${code}`, {
                headers: { 'X-Forwarded-For': `${randomIntBetween(1, 254)}.1.1.1` },
                redirects: 0, 
            });

            // LOGGING: Show the Redirect details (Sampled)
            if (__ITER < 3 && i === 0) {
                console.log(`[GET] Code: ${code} | Status: ${res.status} | Location: ${res.headers['Location'] || res.headers['location']}`);
            }

            check(res, { 'redirect is 302': (r) => r.status === 302 });
            sleep(0.05); 
        }
    } else {
        console.error(`Setup failed! Status: ${shortenRes.status} | Body: ${shortenRes.body}`);
    }
}