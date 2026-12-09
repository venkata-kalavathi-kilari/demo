const API_BASE = '/api';
let authorizationHeader = sessionStorage.getItem('procurement.authorization');
let loginPromptPromise = null;
let currentRole = null;
let currentUsername = null;
let supplierRecords = [];
let orderRecords = [];
let purchaseOrderRecords = [];
let userRecords = [];

if ('scrollRestoration' in history) history.scrollRestoration = 'manual';
window.addEventListener('pageshow', () => window.scrollTo(0, 0));

function showLoginDialog(message = '') {
    let dialog = document.getElementById('auth-dialog');
    if (!dialog) {
        dialog = document.createElement('dialog');
        dialog.className = 'auth-dialog';
        dialog.id = 'auth-dialog';
        dialog.innerHTML = `
            <form class="auth-form">
                <span class="auth-mark">P</span>
                <p class="eyebrow">SECURE WORKSPACE</p>
                <h2>Sign in to ProcureFlow</h2>
                <p class="auth-description">Use your assigned procurement account.</p>
                <label for="auth-username">Username</label>
                <input id="auth-username" name="username" autocomplete="username" required>
                <label for="auth-password">Password</label>
                <input id="auth-password" name="password" type="password" autocomplete="current-password" required>
                <p class="auth-error" role="alert" hidden></p>
                <div class="auth-actions">
                    <button class="auth-submit" type="submit">Sign in</button>
                    <button class="auth-cancel" type="button">Cancel</button>
                </div>
            </form>`;
        document.body.append(dialog);
    }

    return new Promise(resolve => {
        const form = dialog.querySelector('form');
        const error = dialog.querySelector('.auth-error');
        let completed = false;
        const finish = value => {
            if (completed) return;
            completed = true;
            resolve(value);
        };
        form.reset();
        error.textContent = message;
        error.hidden = !message;
        form.onsubmit = event => {
            event.preventDefault();
            const values = new FormData(form);
            try {
                const encoded = btoa(`${values.get('username')}:${values.get('password')}`);
                dialog.close();
                finish(`Basic ${encoded}`);
            } catch {
                error.textContent = 'Username/password must use ASCII characters for Basic sign-in.';
                error.hidden = false;
            }
        };
        dialog.querySelector('.auth-cancel').onclick = () => {
            dialog.close();
            finish(null);
        };
        dialog.oncancel = event => {
            event.preventDefault();
            dialog.close();
            finish(null);
        };
        dialog.showModal();
        dialog.querySelector('#auth-username').focus();
    });
}

async function authenticatedFetch(endpoint, options = {}) {
    const send = () => fetch(`${API_BASE}${endpoint}`, {
        ...options,
        headers: {
            ...(options.body ? { 'Content-Type': 'application/json' } : {}),
            ...(options.headers || {}),
            ...(authorizationHeader ? { Authorization: authorizationHeader } : {})
        }
    });
    let response = await send();
    let loginError = '';
    while (response.status === 401) {
        const prompt = loginPromptPromise || (loginPromptPromise = showLoginDialog(loginError));
        const credentials = await prompt;
        if (loginPromptPromise === prompt) loginPromptPromise = null;
        if (!credentials) throw new Error('Sign in to connect to the procurement system.');
        authorizationHeader = credentials;
        sessionStorage.setItem('procurement.authorization', authorizationHeader);
        response = await send();
        if (response.status === 401) {
            authorizationHeader = null;
            sessionStorage.removeItem('procurement.authorization');
            loginError = 'Sign-in failed. Check your username and password.';
        }
    }
    if (!response.ok) {
        const problem = await response.json().catch(() => null);
        throw new Error(problem?.detail || problem?.message ||
            (response.status === 403 ? 'Your account does not have permission for this action.' : `Request failed (${response.status})`));
    }
    return response;
}

async function fetchAPI(endpoint, options = {}) {
    const response = await authenticatedFetch(endpoint, options);
    return response.status === 204 ? null : response.json();
}

function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, character => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    })[character]);
}

function formatCurrency(value) {
    return `₹${Number(value || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function showError(message) {
    const banner = document.getElementById('error-banner');
    if (!banner) {
        window.alert(message);
        return;
    }
    banner.classList.remove('success-banner');
    banner.textContent = message;
    banner.hidden = false;
}

function showSuccess(message) {
    const banner = document.getElementById('error-banner');
    if (!banner) return;
    banner.classList.add('success-banner');
    banner.textContent = message;
    banner.hidden = false;
    window.setTimeout(() => banner.hidden = true, 3500);
}

function clearError() {
    const banner = document.getElementById('error-banner');
    if (banner) {
        banner.hidden = true;
        banner.classList.remove('success-banner');
    }
}

function setActiveNav() {
    const currentPage = location.pathname.split('/').pop() || 'index.html';
    document.querySelectorAll('.sidebar nav a').forEach(link => {
        link.classList.toggle('active', link.getAttribute('href') === currentPage);
    });
}

async function loadCurrentUser() {
    const session = await fetchAPI('/session');
    currentUsername = session.username;
    currentRole = session.roles.includes('ADMIN') ? 'ADMIN' :
        session.roles.includes('APPROVER') ? 'APPROVER' : 'REQUESTER';
    const username = document.getElementById('current-user');
    const role = document.getElementById('current-role');
    if (username) username.textContent = currentUsername;
    if (role) role.textContent = `${currentRole.toLowerCase()} access`;
    const signOutButton = document.getElementById('sign-out');
    if (signOutButton) signOutButton.hidden = false;
    document.querySelectorAll('[data-admin-only]').forEach(item => {
        item.hidden = currentRole !== 'ADMIN';
    });
    const editor = document.getElementById('supplier-editor');
    if (editor) editor.hidden = currentRole !== 'ADMIN';
    const userEditor = document.getElementById('user-editor');
    if (userEditor && currentRole !== 'ADMIN') userEditor.hidden = true;
    const requisitionPanel = document.getElementById('requisition-form-panel');
    if (requisitionPanel) requisitionPanel.hidden = !['ADMIN', 'REQUESTER'].includes(currentRole);
    const auditPanel = document.getElementById('audit-panel');
    if (auditPanel) auditPanel.hidden = currentRole === 'REQUESTER';

    const requesterName = document.getElementById('requesterName');
    if (requesterName && !requesterName.value) requesterName.value = currentUsername;
    if (document.getElementById('notification-toggle')) loadNotifications();
}

async function populateMasterData() {
    const data = await fetchAPI('/master-data');
    document.querySelectorAll('[data-master]').forEach(select => {
        const values = data[select.dataset.master] || [];
        const placeholder = select.dataset.placeholder || 'Select';
        select.innerHTML = `<option value="">${escapeHtml(placeholder)}</option>` +
            values.map(value => `<option value="${escapeHtml(value)}">${escapeHtml(value)}</option>`).join('');
    });
}

async function loadDashboard() {
    try {
        const [summary, orders, suppliers] = await Promise.all([
            fetchAPI('/reports/summary'), fetchAPI('/orders'), fetchAPI('/suppliers')
        ]);
        document.getElementById('total-orders').textContent = summary.orderCount;
        document.getElementById('pending-orders').textContent = summary.pendingCount || 0;
        document.getElementById('approved-orders').textContent = summary.approvedCount || 0;
        document.getElementById('rejected-orders').textContent = summary.rejectedCount || 0;
        document.getElementById('purchase-order-count').textContent = summary.purchaseOrderCount || 0;
        document.getElementById('active-suppliers').textContent =
            suppliers.filter(supplier => supplier.status === 'ACTIVE').length;
        document.getElementById('total-spend').textContent = formatCurrency(summary.totalSpend);
        document.getElementById('fulfilled-spend').textContent = formatCurrency(summary.fulfilledSpend);
        document.getElementById('pending-spend').textContent = formatCurrency(summary.pendingSpend);

        const recentBody = document.getElementById('recent-orders');
        const latestOrders = orders.slice().sort((a, b) => b.id - a.id).slice(0, 6);
        recentBody.innerHTML = latestOrders.length ? latestOrders.map(order => `
            <tr>
                <td>${escapeHtml(order.requisitionNumber || `#${order.id}`)}</td>
                <td>${escapeHtml(order.itemDescription)}</td>
                <td>${escapeHtml(order.department)}</td>
                <td><span class="badge ${escapeHtml(order.status.toLowerCase())}">${escapeHtml(order.status)}</span></td>
                <td>${formatCurrency(order.totalCost)}</td>
            </tr>`).join('') : '<tr><td colspan="5" class="empty-state">No requisitions yet.</td></tr>';

        if (currentRole !== 'REQUESTER') {
            const audit = await fetchAPI('/audit');
            const auditBody = document.getElementById('audit-table');
            if (auditBody) {
                auditBody.innerHTML = audit.length ? audit.slice(0, 6).map(entry => `
                    <tr><td>${escapeHtml(entry.createdAt?.replace('T', ' ') || '-')}</td>
                    <td>${escapeHtml(entry.entityType)} #${escapeHtml(entry.entityId)}</td>
                    <td>${escapeHtml(entry.action)}</td><td>${escapeHtml(entry.actor || 'system')}</td></tr>`
                ).join('') : '<tr><td colspan="4" class="empty-state">No activity recorded yet.</td></tr>';
            }
        }
    } catch (error) {
        showError(error.message);
    }
}

async function loadSuppliers() {
    try {
        await populateMasterData();
        supplierRecords = await fetchAPI('/suppliers');
        renderSuppliers();
    } catch (error) {
        showError(error.message);
    }
}

function renderSuppliers() {
    const body = document.getElementById('suppliers-table');
    if (!body) return;
    const query = document.getElementById('supplier-search')?.value.trim().toLowerCase() || '';
    const status = document.getElementById('supplier-status-filter')?.value || '';
    const filtered = supplierRecords.filter(supplier =>
        (!status || supplier.status === status) &&
        [supplier.companyName, supplier.contactPerson, supplier.email, supplier.category]
            .some(value => String(value || '').toLowerCase().includes(query)));
    body.innerHTML = filtered.length ? filtered.map(supplier => `
        <tr><td>#${supplier.id}</td><td><strong>${escapeHtml(supplier.companyName)}</strong></td>
        <td>${escapeHtml(supplier.contactPerson || '-')}</td><td>${escapeHtml(supplier.email || '-')}</td>
        <td>${escapeHtml(supplier.category || '-')}</td>
        <td><span class="badge ${escapeHtml(supplier.status.toLowerCase())}">${escapeHtml(supplier.status)}</span></td>
        <td>${currentRole === 'ADMIN'
            ? `<button class="btn-sm btn-secondary" onclick="editSupplier(${supplier.id})">Edit</button><button class="btn-sm btn-danger" onclick="deleteSupplier(${supplier.id})">Delete</button>`
            : '<span class="muted">View only</span>'}</td></tr>`
    ).join('') : '<tr><td colspan="7" class="empty-state">No suppliers match your search.</td></tr>';
}

async function saveSupplier(event) {
    event.preventDefault();
    clearError();
    const form = event.currentTarget;
    const supplier = Object.fromEntries(new FormData(form).entries());
    const id = supplier.id;
    delete supplier.id;
    try {
        await fetchAPI(id ? `/suppliers/${id}` : '/suppliers', {
            method: id ? 'PUT' : 'POST',
            body: JSON.stringify(supplier)
        });
        form.reset();
        document.getElementById('supplier-id').value = '';
        document.getElementById('supplier-submit').textContent = 'Add supplier';
        await loadSuppliers();
        showSuccess(id ? 'Supplier profile updated.' : 'Supplier registered.');
    } catch (error) {
        showError(error.message);
    }
}

async function editSupplier(id) {
    try {
        const supplier = supplierRecords.find(item => item.id === id);
        if (!supplier) throw new Error('Supplier not found');
        document.getElementById('supplier-id').value = supplier.id;
        document.getElementById('companyName').value = supplier.companyName || '';
        document.getElementById('contactPerson').value = supplier.contactPerson || '';
        document.getElementById('supplierEmail').value = supplier.email || '';
        document.getElementById('supplierPhone').value = supplier.phone || '';
        document.getElementById('supplierCategory').value = supplier.category || '';
        document.getElementById('supplierStatus').value = supplier.status || 'ACTIVE';
        document.getElementById('supplier-submit').textContent = 'Save supplier';
        window.scrollTo({ top: 0, behavior: 'smooth' });
    } catch (error) {
        showError(error.message);
    }
}

async function deleteSupplier(id) {
    const supplier = supplierRecords.find(item => item.id === id);
    if (!supplier || !window.confirm(`Delete "${supplier.companyName}"? Suppliers referenced by requisitions cannot be deleted.`)) return;
    try {
        await fetchAPI(`/suppliers/${id}`, { method: 'DELETE' });
        await loadSuppliers();
        showSuccess('Supplier deleted.');
    } catch (error) {
        showError(error.message);
    }
}

async function loadOrders() {
    try {
        await populateMasterData();
        const [orders, suppliers] = await Promise.all([fetchAPI('/orders'), fetchAPI('/suppliers')]);
        orderRecords = orders;
        const supplierSelect = document.getElementById('supplierId');
        if (supplierSelect) {
            const activeSuppliers = suppliers.filter(supplier => supplier.status === 'ACTIVE');
            supplierSelect.innerHTML = '<option value="">Choose a supplier</option>' +
                activeSuppliers.map(supplier => `<option value="${supplier.id}">${escapeHtml(supplier.companyName)}</option>`).join('');
        }
        renderOrders();
    } catch (error) {
        showError(error.message);
    }
}

function renderOrders() {
    const body = document.getElementById('orders-table');
    if (!body) return;
    const query = document.getElementById('order-search')?.value.trim().toLowerCase() || '';
    const status = document.getElementById('order-status-filter')?.value || '';
    const filtered = orderRecords.filter(order =>
        (!status || order.status === status) &&
        [order.requisitionNumber, order.itemDescription, order.department, order.requesterName, order.status]
            .some(value => String(value || '').toLowerCase().includes(query)));
    body.innerHTML = filtered.length ? filtered.slice().sort((a, b) => b.id - a.id).map(order => `
        <tr><td>${escapeHtml(order.requisitionNumber || `#${order.id}`)}</td>
        <td>${escapeHtml(order.itemDescription)}</td><td>${escapeHtml(order.department)}</td>
        <td>${escapeHtml(order.requesterName)}</td><td>${order.quantity}</td><td>${formatCurrency(order.totalCost)}</td>
        <td><span class="badge ${escapeHtml(order.status.toLowerCase())}">${escapeHtml(order.status)}</span></td>
        <td>${orderActions(order)}</td></tr>`
    ).join('') : '<tr><td colspan="8" class="empty-state">No requisitions match your search.</td></tr>';
}

function orderActions(order) {
    if (!['ADMIN', 'APPROVER'].includes(currentRole)) return '<span class="muted">Awaiting approver</span>';
    const actions = {
        PENDING: [['APPROVED', 'Approve', 'btn-success'], ['REJECTED', 'Reject', 'btn-danger']],
        APPROVED: [['ORDERED', 'Create PO', 'btn-info'], ['REJECTED', 'Reject', 'btn-danger']],
        ORDERED: [['FULFILLED', 'Mark fulfilled', 'btn-success']]
    }[order.status] || [];
    return actions.map(([status, label, style]) =>
        `<button class="btn-sm ${style}" onclick="updateOrderStatus(${order.id}, '${status}')">${label}</button>`
    ).join('') || '<span class="muted">Closed</span>';
}

function updateCalculatedTotal() {
    const quantity = Number(document.getElementById('quantity')?.value || 0);
    const unitPrice = Number(document.getElementById('unitPrice')?.value || 0);
    const total = document.getElementById('totalCost');
    if (total) total.value = quantity > 0 && unitPrice > 0 ? (quantity * unitPrice).toFixed(2) : '';
}

async function saveOrder(event) {
    event.preventDefault();
    clearError();
    const fields = Object.fromEntries(new FormData(event.currentTarget).entries());
    const order = {
        supplierId: Number(fields.supplierId),
        itemDescription: fields.itemDescription.trim(),
        itemDetails: fields.itemDetails.trim(),
        quantity: Number(fields.quantity),
        unitPrice: Number(fields.unitPrice),
        totalCost: Number(fields.totalCost),
        requesterName: fields.requesterName.trim(),
        department: fields.department,
        category: fields.category,
        justification: fields.justification.trim(),
        requiredDate: fields.requiredDate || null
    };
    try {
        await fetchAPI('/orders', { method: 'POST', body: JSON.stringify(order) });
        event.currentTarget.reset();
        document.getElementById('totalCost').value = '';
        await loadOrders();
        showSuccess('Requisition submitted for approval.');
    } catch (error) {
        showError(error.message);
    }
}

async function updateOrderStatus(id, status) {
    clearError();
    let comment = '';
    if (status === 'REJECTED') {
        comment = window.prompt('Enter a reason for rejecting this requisition:') || '';
        if (!comment.trim()) {
            showError('A rejection comment is required.');
            return;
        }
    } else if (status === 'APPROVED') {
        comment = window.prompt('Add an approval comment (optional):') || '';
    } else if (!window.confirm(`Confirm moving this requisition to ${status.toLowerCase()}?`)) {
        return;
    }
    try {
        const query = `status=${encodeURIComponent(status)}&comment=${encodeURIComponent(comment)}`;
        await fetchAPI(`/orders/${id}/status?${query}`, { method: 'PUT' });
        await loadOrders();
        showSuccess(`Requisition updated to ${status.toLowerCase()}.`);
    } catch (error) {
        showError(error.message);
    }
}

async function loadPurchaseOrders() {
    try {
        const [pos, requisitions, suppliers] = await Promise.all([
            fetchAPI('/purchase-orders'), fetchAPI('/orders'), fetchAPI('/suppliers')
        ]);
        purchaseOrderRecords = pos.map(po => ({
            ...po,
            requisitionNumber: requisitions.find(req => req.id === po.requisitionId)?.requisitionNumber || `#${po.requisitionId}`,
            supplierName: suppliers.find(supplier => supplier.id === po.supplierId)?.companyName || `Supplier #${po.supplierId}`
        }));
        renderPurchaseOrders();
    } catch (error) {
        showError(error.message);
    }
}

function renderPurchaseOrders() {
    const body = document.getElementById('purchase-orders-table');
    if (!body) return;
    const query = document.getElementById('po-search')?.value.trim().toLowerCase() || '';
    const status = document.getElementById('po-status-filter')?.value || '';
    const filtered = purchaseOrderRecords.filter(po =>
        (!status || po.status === status) &&
        [po.poNumber, po.requisitionNumber, po.supplierName].some(value => String(value || '').toLowerCase().includes(query)));
    body.innerHTML = filtered.length ? filtered.map(po => `
        <tr><td><strong>${escapeHtml(po.poNumber)}</strong></td><td>${escapeHtml(po.requisitionNumber)}</td>
        <td>${escapeHtml(po.supplierName)}</td><td>${formatCurrency(po.totalCost)}</td>
        <td>${escapeHtml(po.createdAt?.slice(0, 10) || '-')}</td>
        <td><span class="badge ${escapeHtml(po.status.toLowerCase())}">${escapeHtml(po.status)}</span></td></tr>`
    ).join('') : '<tr><td colspan="6" class="empty-state">No purchase orders match your search.</td></tr>';
}

async function loadUsers() {
    if (currentRole !== 'ADMIN') {
        showError('Only administrators can manage user accounts.');
        return;
    }
    try {
        userRecords = await fetchAPI('/users');
        renderUsers();
    } catch (error) {
        showError(error.message);
    }
}

function renderUsers() {
    const body = document.getElementById('users-table');
    if (!body) return;
    const query = document.getElementById('user-search')?.value.trim().toLowerCase() || '';
    const filtered = userRecords.filter(user =>
        [user.username, user.email, user.role].some(value => String(value || '').toLowerCase().includes(query)));
    body.innerHTML = filtered.length ? filtered.map(user => `
        <tr><td><strong>${escapeHtml(user.username)}</strong></td><td>${escapeHtml(user.email)}</td>
        <td><span class="badge ${escapeHtml(user.role.toLowerCase())}">${escapeHtml(user.role)}</span></td>
        <td><span class="badge ${user.enabled ? 'active' : 'inactive'}">${user.enabled ? 'ACTIVE' : 'DISABLED'}</span></td>
        <td>${escapeHtml(user.createdAt?.slice(0, 10) || '-')}</td>
        <td><button class="btn-sm ${user.enabled ? 'btn-danger' : 'btn-success'}"
        onclick="toggleUser(${user.id}, ${!user.enabled})">${user.enabled ? 'Disable' : 'Enable'}</button></td></tr>`
    ).join('') : '<tr><td colspan="6" class="empty-state">No users match your search.</td></tr>';
}

async function saveUser(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const user = Object.fromEntries(new FormData(form).entries());
    try {
        await fetchAPI('/users', { method: 'POST', body: JSON.stringify(user) });
        form.reset();
        await loadUsers();
        showSuccess('User account created.');
    } catch (error) {
        showError(error.message);
    }
}

async function toggleUser(id, enabled) {
    const user = userRecords.find(item => item.id === id);
    if (!user || !window.confirm(`${enabled ? 'Enable' : 'Disable'} ${user.username}'s account?`)) return;
    try {
        await fetchAPI(`/users/${id}/enabled?enabled=${enabled}`, { method: 'PATCH' });
        await loadUsers();
        showSuccess(`Account ${enabled ? 'enabled' : 'disabled'}.`);
    } catch (error) {
        showError(error.message);
    }
}

async function loadNotifications() {
    try {
        const notifications = await fetchAPI('/notifications');
        const toggle = document.getElementById('notification-toggle');
        const panel = document.getElementById('notification-panel');
        if (!toggle || !panel) return;
        const unread = notifications.filter(notification => !notification.read).length;
        toggle.innerHTML = `Notifications${unread ? `<span class="notification-count">${unread}</span>` : ''}`;
        panel.innerHTML = notifications.length ? notifications.map(notification => `
            <button class="notification-item ${notification.read ? '' : 'unread'}" onclick="markNotificationRead(${notification.id})">
                <strong>${escapeHtml(notification.title)}</strong><span>${escapeHtml(notification.message)}</span>
                <small>${escapeHtml(notification.createdAt?.replace('T', ' ') || '')}</small>
            </button>`).join('') : '<p class="empty-state">No notifications.</p>';
    } catch (error) {
        showError(error.message);
    }
}

async function markNotificationRead(id) {
    try {
        await fetchAPI(`/notifications/${id}/read`, { method: 'PUT' });
        await loadNotifications();
    } catch (error) {
        showError(error.message);
    }
}

async function loadReports() {
    try {
        const [summary, orders] = await Promise.all([fetchAPI('/reports/summary'), fetchAPI('/orders')]);
        document.getElementById('rep-total-spent').textContent = formatCurrency(summary.totalSpend);
        document.getElementById('rep-fulfilled-spent').textContent = formatCurrency(summary.fulfilledSpend);
        document.getElementById('rep-pending-spent').textContent = formatCurrency(summary.pendingSpend);
        document.getElementById('rep-order-count').textContent = summary.orderCount;
        const statuses = ['PENDING', 'APPROVED', 'REJECTED', 'ORDERED', 'FULFILLED'];
        document.getElementById('status-breakdown-table').innerHTML = statuses.map(status => {
            const matching = orders.filter(order => order.status === status);
            const amount = matching.reduce((total, order) => total + Number(order.totalCost || 0), 0);
            return `<tr><td><span class="badge ${status.toLowerCase()}">${status}</span></td>
                <td>${matching.length}</td><td>${formatCurrency(amount)}</td></tr>`;
        }).join('');
        const categories = [...new Set(orders.map(order => order.category || 'Uncategorized'))];
        document.getElementById('category-breakdown-table').innerHTML = categories.length ? categories.map(category => {
            const matching = orders.filter(order => (order.category || 'Uncategorized') === category);
            const amount = matching.reduce((total, order) => total + Number(order.totalCost || 0), 0);
            return `<tr><td>${escapeHtml(category)}</td><td>${matching.length}</td><td>${formatCurrency(amount)}</td></tr>`;
        }).join('') : '<tr><td colspan="3" class="empty-state">No spend recorded yet.</td></tr>';
    } catch (error) {
        showError(error.message);
    }
}

async function downloadCsv() {
    try {
        const response = await authenticatedFetch('/reports/orders.csv');
        const blob = await response.blob();
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = 'procurement-orders.csv';
        link.click();
        window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (error) {
        showError(error.message);
    }
}

function signOut() {
    authorizationHeader = null;
    sessionStorage.removeItem('procurement.authorization');
    location.reload();
}

document.addEventListener('DOMContentLoaded', () => {
    setActiveNav();
    if (location.protocol === 'file:') {
        showError('Open this app from http://localhost:8081/ so it can connect to Spring Boot and MySQL.');
        document.querySelectorAll('form input, form select, form textarea, form button').forEach(control => {
            control.disabled = true;
        });
        return;
    }
    document.getElementById('supplier-form')?.addEventListener('submit', saveSupplier);
    document.getElementById('order-form')?.addEventListener('submit', saveOrder);
    document.getElementById('user-form')?.addEventListener('submit', saveUser);
    document.getElementById('sign-out')?.addEventListener('click', signOut);
    document.getElementById('notification-toggle')?.addEventListener('click', () => {
        const panel = document.getElementById('notification-panel');
        panel.hidden = !panel.hidden;
        if (!panel.hidden) loadNotifications();
    });
    ['quantity', 'unitPrice'].forEach(id =>
        document.getElementById(id)?.addEventListener('input', updateCalculatedTotal));
    document.getElementById('supplier-search')?.addEventListener('input', renderSuppliers);
    document.getElementById('supplier-status-filter')?.addEventListener('change', renderSuppliers);
    document.getElementById('order-search')?.addEventListener('input', renderOrders);
    document.getElementById('order-status-filter')?.addEventListener('change', renderOrders);
    document.getElementById('po-search')?.addEventListener('input', renderPurchaseOrders);
    document.getElementById('po-status-filter')?.addEventListener('change', renderPurchaseOrders);
    document.getElementById('user-search')?.addEventListener('input', renderUsers);

    loadCurrentUser().then(() => {
        if (document.getElementById('total-orders')) loadDashboard();
        if (document.getElementById('suppliers-table')) loadSuppliers();
        if (document.getElementById('orders-table')) loadOrders();
        if (document.getElementById('status-breakdown-table')) loadReports();
        if (document.getElementById('purchase-orders-table')) loadPurchaseOrders();
        if (document.getElementById('users-table')) loadUsers();
    }).catch(error => showError(error.message));
});
