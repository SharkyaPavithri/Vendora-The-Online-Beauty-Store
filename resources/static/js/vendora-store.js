/* VendoraStore — cart in localStorage; catalog, auth, and orders live on Spring Boot /api */
const VendoraStore = {
    KEYS: {
        products: 'vendora_products',
        cart: 'vendora_cart',
        orders: 'vendora_orders',
        notifications: 'vendora_notifications',
        partnerships: 'vendora_partnerships',
        tokens: 'vendora_partner_tokens',
        supplierProducts: 'vendora_supplier_products',
        restockRequests: 'vendora_restock_requests',
        purchaseOrders: 'vendora_purchase_orders',
        user: 'loggedInUser'
    },

    useApi: false,
    ready: null,
    _cache: {
        products: [],
        orders: [],
        partnerships: [],
        notifications: [],
        supplierProducts: [],
        restockRequests: [],
        purchaseOrders: [],
        stats: null
    },

    init() {
        if (!this.ready) {
            this.ready = this._init();
        }
        return this.ready;
    },

    async _init() {
        this.useApi = typeof VendoraApi !== 'undefined' && await VendoraApi.isAvailable();
        if (this.useApi) {
            await this.refreshFromApi();
        } else {
            this.initLocalStorage();
        }
        document.documentElement.dataset.vendoraMode = this.useApi ? 'api' : 'offline';
        return this;
    },

    requireApi(action = 'complete this action') {
        if (!this.useApi) {
            throw new Error(`Start the Vendora server (mvn spring-boot:run) to ${action}.`);
        }
    },

    async safeGet(path, fallback) {
        try { return await VendoraApi.get(path); } catch { return fallback; }
    },

    async refreshFromApi() {
        const [products, orders, partnerships, supplierProducts, restockRequests, purchaseOrders, stats] = await Promise.all([
            VendoraApi.get('/products'),
            this.safeGet('/orders', []),
            this.safeGet('/partnerships', []),
            this.safeGet('/supplier/products', []),
            this.safeGet('/supplier/restock', []),
            this.safeGet('/admin/purchase-orders', []),
            this.safeGet('/admin/stats', null)
        ]);
        this._cache.products = products.map(this.normalizeProduct);
        this._cache.orders = orders;
        this._cache.partnerships = partnerships;
        this._cache.supplierProducts = (supplierProducts || []).map(this.normalizeSupplierProduct);
        this._cache.restockRequests = restockRequests;
        this._cache.purchaseOrders = purchaseOrders;
        this._cache.stats = stats;
    },

    normalizeProduct(p) {
        return { ...p, price: Number(p.price) };
    },

    normalizeSupplierProduct(p) {
        return { ...p, price: Number(p.price) };
    },

    initLocalStorage() {
        [this.KEYS.cart, this.KEYS.orders, this.KEYS.notifications, this.KEYS.partnerships,
            this.KEYS.restockRequests, this.KEYS.purchaseOrders, this.KEYS.tokens,
            this.KEYS.products, this.KEYS.supplierProducts].forEach(key => {
            if (!localStorage.getItem(key)) localStorage.setItem(key, JSON.stringify([]));
        });
    },

    read(key) {
        try { return JSON.parse(localStorage.getItem(key) || '[]'); } catch { return []; }
    },

    write(key, data) {
        localStorage.setItem(key, JSON.stringify(data));
    },

    getProducts() {
        return this.useApi ? this._cache.products : [];
    },

    getProduct(id) {
        return this.getProducts().find(p => p.id === id);
    },

    getCart() { return this.read(this.KEYS.cart); },
    saveCart(cart) { this.write(this.KEYS.cart, cart); },

    addToCart(productId, qty = 1) {
        const product = this.getProduct(productId);
        if (!product) return false;
        const cart = this.getCart();
        const existing = cart.find(i => i.productId === productId);
        if (existing) existing.qty += qty;
        else cart.push({ productId, qty, name: product.name, price: product.price, image: product.image });
        this.saveCart(cart);
        return true;
    },

    updateCartQty(productId, qty) {
        let cart = this.getCart();
        if (qty <= 0) cart = cart.filter(i => i.productId !== productId);
        else cart = cart.map(i => i.productId === productId ? { ...i, qty } : i);
        this.saveCart(cart);
    },

    removeFromCart(productId) {
        this.saveCart(this.getCart().filter(i => i.productId !== productId));
    },

    clearCart() { this.saveCart([]); },

    cartTotal() {
        return this.getCart().reduce((sum, i) => sum + i.price * i.qty, 0);
    },

    cartCount() {
        return this.getCart().reduce((sum, i) => sum + i.qty, 0);
    },

    getOrders() {
        return this.useApi ? this._cache.orders : [];
    },

    getOrder(ref) {
        return this.getOrders().find(o => o.reference === ref);
    },

    async createOrder({ customer, phone, address, paymentMethod, cardLast4, cardBrand, email }) {
        const cart = this.getCart();
        if (!cart.length) return null;

        this.requireApi('place orders');
        const order = await VendoraApi.post('/orders', {
            customer: customer || this.getUser()?.name || 'Guest',
            email: email || this.getUser()?.email || '',
            phone,
            address,
            paymentMethod,
            cardLast4,
            cardBrand,
            items: cart.map(item => ({ productId: item.productId, qty: item.qty }))
        });
        this._cache.orders.unshift(order);
        this.clearCart();
        return order;
    },

    async saveProduct(data, id) {
        this.requireApi('manage the catalogue');
        const product = id
            ? await VendoraApi.put(`/products/${encodeURIComponent(id)}`, data)
            : await VendoraApi.post('/products', data);
        const normalized = this.normalizeProduct(product);
        const idx = this._cache.products.findIndex(p => p.id === normalized.id);
        if (idx === -1) this._cache.products.push(normalized);
        else this._cache.products[idx] = normalized;
        return normalized;
    },

    async deleteProduct(id) {
        this.requireApi('remove catalogue products');
        await VendoraApi.delete(`/products/${encodeURIComponent(id)}`);
        this._cache.products = this._cache.products.filter(p => p.id !== id);
    },

    async assignOrder(reference, agentId) {
        this.requireApi('assign deliveries');
        const order = await VendoraApi.put(`/orders/${encodeURIComponent(reference)}/assign`, { agentId });
        const idx = this._cache.orders.findIndex(o => o.reference === reference);
        if (idx !== -1) this._cache.orders[idx] = order;
        else this._cache.orders.unshift(order);
        return order;
    },

    async updateOrderStatus(reference, status) {
        this.requireApi('update deliveries');
        const order = await VendoraApi.put(`/orders/${encodeURIComponent(reference)}/status`, { status });
        const idx = this._cache.orders.findIndex(o => o.reference === reference);
        if (idx !== -1) this._cache.orders[idx] = order;
        else this._cache.orders.unshift(order);
        return order;
    },

    getPartnerships() {
        return this.useApi ? this._cache.partnerships : [];
    },

    getPartnership(id) {
        return this.getPartnerships().find(p => p.id === id);
    },

    async submitPartnership(data) {
        this.requireApi('submit partnership applications');
        const entry = data instanceof FormData
            ? await VendoraApi.postForm('/partnerships', data)
            : await VendoraApi.post('/partnerships', data);
        this._cache.partnerships.unshift(entry);
        return entry;
    },

    async approvePartnership(id) {
        this.requireApi('approve partnerships');
        const result = await VendoraApi.post(`/partnerships/${id}/approve`, {});
        const idx = this._cache.partnerships.findIndex(p => p.id === id);
        if (idx !== -1) this._cache.partnerships[idx] = result.partnership;
        return result;
    },

    async rejectPartnership(id, reason = '') {
        this.requireApi('reject partnerships');
        const p = await VendoraApi.post(`/partnerships/${id}/reject`, { reason });
        const idx = this._cache.partnerships.findIndex(x => x.id === id);
        if (idx !== -1) this._cache.partnerships[idx] = p;
        return p;
    },

    async validateToken(token) {
        if (!this.useApi) return null;
        try {
            return await VendoraApi.get(`/partnerships/token/${encodeURIComponent(token)}`);
        } catch {
            return null;
        }
    },

    async activatePartner(token, password) {
        this.requireApi('activate your partner account');
        const user = await VendoraApi.post('/partnerships/activate', { token, password });
        localStorage.setItem(this.KEYS.user, JSON.stringify(user));
        await this.refreshFromApi();
        return user;
    },

    async loadNotifications(role) {
        if (!this.useApi) return [];
        const user = this.getUser();
        const q = role === 'customer' && user?.email ? `?role=${role}&email=${encodeURIComponent(user.email)}` : `?role=${role}`;
        return VendoraApi.get(`/notifications${q}`);
    },

    async markAllRead(role) {
        if (!this.useApi) return;
        await VendoraApi.post(`/notifications/read?role=${encodeURIComponent(role)}`, {});
    },

    getSupplierProducts() {
        return this.useApi ? this._cache.supplierProducts : [];
    },

    async addSupplierProduct(data) {
        this.requireApi('manage supplier products');
        const sp = await VendoraApi.post('/supplier/products', data);
        this._cache.supplierProducts.push(this.normalizeSupplierProduct(sp));
        return sp;
    },

    getRestockRequests() {
        return this.useApi ? this._cache.restockRequests : [];
    },

    async submitRestockRequest(data) {
        this.requireApi('submit restock requests');
        const req = await VendoraApi.post('/supplier/restock', data);
        this._cache.restockRequests.unshift(req);
        return req;
    },

    getPurchaseOrders() {
        return this.useApi ? this._cache.purchaseOrders : [];
    },

    async createPurchaseOrder(data) {
        this.requireApi('create purchase orders');
        const po = await VendoraApi.post('/admin/purchase-orders', data);
        this._cache.purchaseOrders.unshift(po);
        return po;
    },

    getUser() {
        try { return JSON.parse(localStorage.getItem(this.KEYS.user) || 'null'); } catch { return null; }
    },

    async login(email, password) {
        this.requireApi('sign in');
        const user = await VendoraApi.post('/auth/login', { email, password });
        localStorage.setItem(this.KEYS.user, JSON.stringify(user));
        return user;
    },

    logout() {
        const user = this.getUser();
        if (user?.token && typeof VendoraApi !== 'undefined') {
            fetch(`${VendoraApi.base}/auth/logout`, {
                method: 'POST',
                headers: VendoraApi.authHeaders(),
                keepalive: true
            }).catch(() => {});
        }
        localStorage.removeItem(this.KEYS.user);
    },

    generateRef() {
        const d = new Date();
        const date = d.toISOString().slice(0, 10).replace(/-/g, '');
        const rand = Math.random().toString(36).substring(2, 6).toUpperCase();
        return `VND-${date}-${rand}`;
    },

    formatCurrency(n) {
        return `Rs. ${Number(n).toLocaleString('en-LK')}`;
    },

    formatDate(iso) {
        return new Date(iso).toLocaleString('en-LK', { year: 'numeric', month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
    },

    dashboardStats() {
        if (this.useApi && this._cache.stats) {
            const s = this._cache.stats;
            return {
                users: Number(s.users),
                suppliers: Number(s.suppliers),
                delivery: Number(s.delivery),
                orders: Number(s.orders),
                revenue: Number(s.revenue),
                lowStock: Number(s.lowStock)
            };
        }
        return {
            users: 0,
            suppliers: 0,
            delivery: 0,
            orders: 0,
            revenue: 0,
            lowStock: 0
        };
    }
};
