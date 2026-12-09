const API_BASE = 'http://localhost:8081/api';

async function fetchAPI(endpoint) {
    try {
        const res = await fetch(`${API_BASE}${endpoint}`);
        return await res.json();
    } catch (err) {
        console.error(`Error fetching ${endpoint}:`, err);
        return [];
    }
}

async function loadDashboardCounts() {
    const orders = await fetchAPI('/orders');
    const suppliers = await fetchAPI('/suppliers');
    
    if (document.getElementById('total-orders')) {
        document.getElementById('total-orders').innerText = orders.length;
    }
    if (document.getElementById('total-suppliers')) {
        document.getElementById('total-suppliers').innerText = suppliers.length;
    }
    const pending = orders.filter(o => o.status === 'PENDING').length;
    if (document.getElementById('pending-orders')) {
        document.getElementById('pending-orders').innerText = pending;
    }
}