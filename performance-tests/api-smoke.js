import http from 'k6/http';
import { check, sleep } from 'k6';

const baseUrl = __ENV.BASE_URL || 'http://host.docker.internal:8080';
const accessToken = __ENV.ACCESS_TOKEN;

if (!accessToken) {
    throw new Error('ACCESS_TOKEN must be provided');
}

const jsonHeaders = {
    Authorization: `Bearer ${accessToken}`,
    Accept: 'application/json',
    'Content-Type': 'application/json'
};

function currentMonth() {
    const now = new Date();
    const month = String(now.getUTCMonth() + 1).padStart(2, '0');
    return `${now.getUTCFullYear()}-${month}`;
}

function todayDate() {
    return new Date().toISOString().slice(0, 10);
}

function randomKey() {
    return `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

export const options = {
    vus: 2,
    duration: '30s',
    thresholds: {
        checks: ['rate>0.99'],
        http_req_failed: ['rate<0.01'],
        http_req_duration: ['p(95)<500']
    }
};

export function setup() {
    const accountPayload = JSON.stringify({
        name: `k6-smoke-${Date.now()}`,
        accountType: 'CHECKING',
        openingBalance: 1000.0
    });

    const createRes = http.post(`${baseUrl}/api/v1/accounts`, accountPayload, {
        headers: jsonHeaders,
        tags: { endpoint: 'create-account' }
    });

    check(createRes, {
        'setup account created': r => r.status === 201
    });

    return {
        accountId: createRes.json('id')
    };
}

export default function (data) {
    const month = currentMonth();

    const listRes = http.get(`${baseUrl}/api/v1/transactions?page=0&size=20`, {
        headers: jsonHeaders,
        tags: { endpoint: 'list-transactions' }
    });
    check(listRes, {
        'list transactions is 200': r => r.status === 200
    });

    if (data?.accountId) {
        const createTxRes = http.post(
            `${baseUrl}/api/v1/transactions`,
            JSON.stringify({
                accountId: data.accountId,
                transactionType: 'EXPENSE',
                amount: 12.5,
                merchant: 'K6 Smoke Cafe',
                description: 'Smoke write',
                transactionDate: todayDate()
            }),
            {
                headers: {
                    ...jsonHeaders,
                    'Idempotency-Key': `k6-${__VU}-${__ITER}-${randomKey()}`
                },
                tags: { endpoint: 'create-transaction' }
            }
        );

        check(createTxRes, {
            'create transaction is 201': r => r.status === 201
        });

        if (createTxRes.status === 201) {
            const txId = createTxRes.json('id');
            const txVersion = createTxRes.json('version');
            const updateRes = http.put(
                `${baseUrl}/api/v1/transactions/${txId}`,
                JSON.stringify({
                    accountId: data.accountId,
                    transactionType: 'EXPENSE',
                    amount: 15.0,
                    merchant: 'K6 Smoke Cafe Updated',
                    description: 'Smoke update',
                    transactionDate: todayDate(),
                    version: txVersion
                }),
                {
                    headers: jsonHeaders,
                    tags: { endpoint: 'update-transaction' }
                }
            );
            check(updateRes, {
                'update transaction is 200': r => r.status === 200
            });
        }
    }

    const cashFlowRes = http.get(
        `${baseUrl}/api/v1/summaries/cash-flow?month=${month}`,
        { headers: jsonHeaders, tags: { endpoint: 'summary-cash-flow' } }
    );
    check(cashFlowRes, {
        'cash flow summary is 200': r => r.status === 200
    });

    const categoryRes = http.get(
        `${baseUrl}/api/v1/summaries/category-spending?month=${month}`,
        { headers: jsonHeaders, tags: { endpoint: 'summary-category-spending' } }
    );
    check(categoryRes, {
        'category summary is 200': r => r.status === 200
    });

    const budgetUsageRes = http.get(
        `${baseUrl}/api/v1/budgets/usage?month=${month}`,
        { headers: jsonHeaders, tags: { endpoint: 'budget-usage' } }
    );
    check(budgetUsageRes, {
        'budget usage is 200': r => r.status === 200
    });

    sleep(1);
}
