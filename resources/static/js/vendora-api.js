/* Vendora REST client — /Vendora/api (health, auth, catalog, orders) */
const VendoraApi = {
    base: '/Vendora/api',

    async isAvailable() {
        try {
            const res = await fetch(`${this.base}/health`, { method: 'GET', cache: 'no-store' });
            return res.ok;
        } catch {
            return false;
        }
    },

    authHeaders(extra = {}) {
        const headers = { Accept: 'application/json', ...extra };
        try {
            const user = JSON.parse(localStorage.getItem('loggedInUser') || 'null');
            if (user?.token) headers.Authorization = `Bearer ${user.token}`;
        } catch { /* signed out */ }
        return headers;
    },

    async get(path) {
        const res = await fetch(`${this.base}${path}`, { headers: this.authHeaders() });
        if (!res.ok) throw new Error(await this.errorMessage(res));
        if (res.status === 204) return null;
        return res.json();
    },

    async postForm(path, formData) {
        const res = await fetch(`${this.base}${path}`, {
            method: 'POST',
            headers: this.authHeaders(),
            body: formData
        });
        if (!res.ok) throw new Error(await this.errorMessage(res));
        return res.json();
    },

    async post(path, body) {
        const res = await fetch(`${this.base}${path}`, {
            method: 'POST',
            headers: this.authHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(body ?? {})
        });
        if (!res.ok) throw new Error(await this.errorMessage(res));
        if (res.status === 204) return null;
        return res.json();
    },

    async delete(path) {
        const res = await fetch(`${this.base}${path}`, { method: 'DELETE', headers: this.authHeaders() });
        if (!res.ok) throw new Error(await this.errorMessage(res));
        return null;
    },

    async put(path, body) {
        const res = await fetch(`${this.base}${path}`, {
            method: 'PUT',
            headers: this.authHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(body ?? {})
        });
        if (!res.ok) throw new Error(await this.errorMessage(res));
        return res.json();
    },

    async errorMessage(res) {
        try {
            const data = await res.json();
            return data.error || data.message || res.statusText;
        } catch {
            return res.statusText || 'Request failed';
        }
    }
};
