/* VendoraPages — page-specific init via body[data-page] */
const VendoraPages = {
    init() {
        const shell = document.querySelector('.app-shell');
        const page = document.body.dataset.page || shell?.dataset.page;
        const app = shell?.dataset.app;
        return this._runPageInit(page, app);
    },

    async _runPageInit(page, app) {
        const handlers = {
            shopping: () => this.initShop(),
            cart: () => this.initCart(),
            checkout: () => this.initCheckout(),
            receipt: () => this.initReceipt(),
            orders: () => app === 'admin' ? this.initAdminOrders() : this.initOrders('customer'),
            tracking: () => this.initTracking(),
            notification: () => this.initNotifications(),
            product: () => this.initProductDetail(),
            partnership_apply: () => this.initPartnershipApply(),
            partnership_requests: () => this.initPartnershipRequests(),
            dashboard: () => app === 'admin' ? this.initAdminDashboard()
                : app === 'agent' ? this.initAgentDashboard()
                : app === 'supplier' ? this.initSupplierDashboard()
                : null,
            products: () => app === 'admin' ? this.initAdminProducts() : null,
            agents: () => this.initAdminAgents(),
            suppliers: () => this.initAdminSuppliers(),
            purchase_orders: () => this.initPurchaseOrders(),
            deliveries: () => this.initDeliveries(),
            my_products: () => this.initSupplierProducts(),
            restock: () => this.initRestock(),
            assignments: () => this.initAssignments(),
            confirm_registration: () => this.initConfirmRegistration(),
            customers: () => this.initCustomers(),
            reports: () => this.initReports(),
            profile: () => this.initProfile()
        };
        if (handlers[page]) await handlers[page]();
        this.initIndexSearch();
        this.initHomeUi();
        this.updateCartBadge();
        document.addEventListener('cart-updated', () => this.updateCartBadge());
    },

    updateCartBadge() {
        const count = VendoraStore.cartCount();
        document.querySelectorAll('[data-cart-count]').forEach(el => {
            el.textContent = count;
            el.style.display = count ? '' : 'none';
        });
    },

    initIndexSearch() {
        const grid = document.getElementById('indexProductGrid');
        if (!grid) return;

        const filterGrid = (query) => {
            const q = (query || '').trim().toLowerCase();
            grid.querySelectorAll('.product-card').forEach(card => {
                const name = card.querySelector('.product-name')?.textContent.toLowerCase() || '';
                card.style.display = !q || name.includes(q) ? '' : 'none';
            });
        };

        const render = () => {
            const products = VendoraStore.getProducts().slice(0, 4);
            grid.innerHTML = products.length
                ? products.map(p => VendoraUI.productCard(p, '/Vendora/images/')).join('')
                : '<p class="empty-state">No products loaded. Start the server with <code>mvn spring-boot:run</code> and refresh.</p>';
            VendoraUI.bindAddToCart(grid);
            const search = document.getElementById('productSearch');
            if (search?.value) filterGrid(search.value);
        };

        render();

        const search = document.getElementById('productSearch');
        const form = document.getElementById('indexSearchForm');
        search?.addEventListener('input', () => filterGrid(search.value));
        search?.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                const q = search.value.trim();
                if (q) {
                    window.location.href = `/Vendora/shop?q=${encodeURIComponent(q)}`;
                }
            }
        });
        form?.addEventListener('submit', (e) => {
            e.preventDefault();
            const q = search?.value.trim();
            if (q) {
                window.location.href = `/Vendora/shop?q=${encodeURIComponent(q)}`;
            } else {
                filterGrid('');
            }
        });
    },

    initShop() {
        const grid = document.querySelector('.product-grid');
        const search = document.querySelector('.shop-toolbar .search-input');
        const category = document.querySelector('.shop-toolbar select');
        if (!grid) return;

        const render = () => {
            const q = (search?.value || new URLSearchParams(location.search).get('q') || '').toLowerCase();
            if (search && q && !search.value) search.value = q;
            const cat = category?.value || 'All Categories';
            const products = VendoraStore.getProducts().filter(p => {
                const matchQ = !q || p.name.toLowerCase().includes(q) || p.category.toLowerCase().includes(q);
                const matchC = cat === 'All Categories' || p.category === cat;
                return matchQ && matchC;
            });
            grid.innerHTML = products.length
                ? products.map(p => VendoraUI.productCard(p, '/Vendora/images/')).join('')
                : (VendoraStore.useApi
                    ? '<p class="empty-state">No products match your search.</p>'
                    : '<p class="empty-state">Catalog unavailable. Run <code>mvn spring-boot:run</code> and refresh.</p>');
            VendoraUI.bindAddToCart(grid);
        };

        const qParam = (new URLSearchParams(location.search).get('q') || '').trim();
        if (category) {
            const cats = ['All Categories', ...new Set(VendoraStore.getProducts().map(p => p.category))];
            category.innerHTML = cats.map(c => `<option>${c}</option>`).join('');
            const matchCat = cats.find(c => c.toLowerCase() === qParam.toLowerCase());
            if (matchCat) {
                category.value = matchCat;
                if (search) search.value = '';
            }
        }
        search?.addEventListener('input', render);
        category?.addEventListener('change', render);
        render();
    },

    initCart() {
        const tbody = document.getElementById('cartBody');
        const summary = document.querySelector('.order-summary-card');
        if (!tbody) return;

        const money = (cart) => {
            const sub = cart.length ? VendoraStore.cartTotal() : 0;
            const del = cart.length ? 350 : 0;
            return { sub, del, total: sub + del };
        };
        const paintSummary = (cart) => {
            const totals = money(cart);
            const rows = summary?.querySelectorAll('.summary-row strong');
            if (rows?.[0]) rows[0].textContent = VendoraStore.formatCurrency(totals.sub);
            if (rows?.[1]) rows[1].textContent = VendoraStore.formatCurrency(totals.del);
            const totalEl = summary?.querySelector('.total-row strong');
            if (totalEl) totalEl.textContent = VendoraStore.formatCurrency(totals.total);
            const checkout = summary?.querySelector('a[href*="checkout"]');
            if (checkout) checkout.classList.toggle('hidden', !cart.length);
        };
        const render = () => {
            const cart = VendoraStore.getCart();
            paintSummary(cart);
            if (!cart.length) {
                tbody.innerHTML = '<tr><td colspan="4" class="empty-state">Your cart is empty. <a href="/Vendora/shop">Continue shopping</a></td></tr>';
                return;
            }
            tbody.innerHTML = cart.map(item => `
                <tr data-id="${item.productId}">
                    <td><img src="/Vendora/images/${item.image}" alt=""> ${item.name}</td>
                    <td><input type="number" value="${item.qty}" min="1" class="qty-input" data-id="${item.productId}"></td>
                    <td>${VendoraStore.formatCurrency(item.price * item.qty)}</td>
                    <td><button type="button" class="btn btn-sm btn-cancel remove-item" data-id="${item.productId}">Remove</button></td>
                </tr>`).join('');

            tbody.querySelectorAll('.qty-input').forEach(inp => {
                inp.addEventListener('change', () => {
                    VendoraStore.updateCartQty(inp.dataset.id, parseInt(inp.value, 10) || 1);
                    render();
                    document.dispatchEvent(new CustomEvent('cart-updated'));
                });
            });
            tbody.querySelectorAll('.remove-item').forEach(btn => {
                btn.addEventListener('click', () => {
                    VendoraStore.removeFromCart(btn.dataset.id);
                    render();
                    document.dispatchEvent(new CustomEvent('cart-updated'));
                });
            });
        };
        render();
    },

    initCheckout() {
        const form = document.getElementById('checkoutForm');
        const summary = document.querySelector('.order-summary-card');
        const cart = VendoraStore.getCart();
        const sub = cart.length ? VendoraStore.cartTotal() : 0;
        const del = cart.length ? 350 : 0;
        if (summary) {
            const rows = summary.querySelectorAll('.summary-row');
            if (rows[0]) rows[0].innerHTML = `<span>Items (${VendoraStore.cartCount()})</span><strong>${VendoraStore.formatCurrency(sub)}</strong>`;
            if (rows[1]) rows[1].innerHTML = `<span>Delivery</span><strong>${VendoraStore.formatCurrency(del)}</strong>`;
            summary.querySelector('.total-row strong').textContent = VendoraStore.formatCurrency(sub + del);
        }
        if (!cart.length) {
            VendoraUI.toast('Cart is empty', 'warning');
            setTimeout(() => { window.location.href = '/Vendora/shop'; }, 1500);
            return;
        }
        const user = VendoraStore.getUser();
        const gate = document.getElementById('checkoutGate');
        const body = document.getElementById('checkoutBody');
        if (!user?.token) {
            gate?.classList.remove('hidden');
            if (body) body.classList.add('hidden');
            return;
        }
        const nameEl = document.getElementById('fullName');
        const phoneEl = document.getElementById('phone');
        const addressEl = document.getElementById('address');
        if (nameEl) nameEl.value = user.name || '';
        if (phoneEl) {
            phoneEl.value = user.phone || '';
            if (!user.phone) {
                phoneEl.readOnly = false;
                phoneEl.classList.remove('input-readonly');
                phoneEl.placeholder = '07XXXXXXXX';
            }
        }
        if (addressEl) {
            addressEl.value = user.address || '';
            if (!user.address) {
                addressEl.readOnly = false;
                addressEl.classList.remove('input-readonly');
                addressEl.placeholder = 'Add the address saved on your account';
            }
        }
        const cardFields = document.getElementById('cardFields');
        const syncPay = () => {
            const cod = form?.querySelector('input[name="pay"]:checked')?.value === 'cod';
            cardFields?.classList.toggle('hidden', !!cod);
        };
        form?.querySelectorAll('input[name="pay"]').forEach(radio => radio.addEventListener('change', syncPay));
        const other = document.getElementById('otherFields');
        form?.querySelectorAll('input[name="orderFor"]').forEach(radio => {
            radio.addEventListener('change', () => {
                const forOther = radio.value === 'other' && radio.checked;
                other?.classList.toggle('hidden', !forOther);
                const buyerAddress = document.getElementById('buyerAddress');
                const buyerPhone = document.getElementById('buyerPhone');
                if (buyerAddress) buyerAddress.value = addressEl?.value || '';
                if (buyerPhone) buyerPhone.value = phoneEl?.value || '';
            });
        });
        form?.addEventListener('submit', async e => {
            e.preventDefault();
            const forOther = form.querySelector('input[name="orderFor"]:checked')?.value === 'other';
            const paymentMethod = form.querySelector('input[name="pay"]:checked')?.value || 'card';
            let cardLast4 = '';
            let cardBrand = 'Card';
            if (paymentMethod === 'card') {
                const number = (document.getElementById('cardNumber')?.value || '').replace(/\D/g, '');
                const expiry = document.getElementById('cardExpiry')?.value.trim() || '';
                const cvv = (document.getElementById('cardCvv')?.value || '').replace(/\D/g, '');
                const cardName = document.getElementById('cardName')?.value.trim() || '';
                if (!cardName || number.length < 13 || number.length > 19 || !/^\d{2}\/\d{2}$/.test(expiry) || cvv.length < 3) {
                    VendoraUI.toast('Enter the card name, number, expiry, and CVV', 'warning');
                    return;
                }
                cardLast4 = number.slice(-4);
                cardBrand = number.startsWith('4') ? 'Visa' : number.startsWith('5') ? 'Mastercard' : 'Card';
            }
            const ownName = nameEl?.value.trim();
            const ownPhone = phoneEl?.value.trim();
            const ownAddress = addressEl?.value.trim();
            if (!ownName || !ownPhone || !ownAddress) {
                VendoraUI.toast('Your account needs a name, phone, and address', 'warning');
                return;
            }
            let customer = ownName;
            let phone = ownPhone;
            let address = ownAddress;
            if (forOther) {
                const recipientName = document.getElementById('recipientName')?.value.trim();
                const deliveryAddress = document.getElementById('deliveryAddress')?.value.trim();
                const recipientPhone = document.getElementById('recipientPhone')?.value.trim();
                if (!recipientName || !deliveryAddress || !recipientPhone) {
                    VendoraUI.toast('Enter the recipient name, delivery address, and phone', 'warning');
                    return;
                }
                if (recipientPhone === ownPhone) {
                    VendoraUI.toast('Recipient phone must be different from yours', 'warning');
                    return;
                }
                customer = recipientName;
                phone = recipientPhone;
                address = `Deliver to ${recipientName}, ${deliveryAddress}. Recipient phone ${recipientPhone}. Ordered by ${ownName}, ${ownPhone}, ${ownAddress}.`;
            }
            const submitBtn = form.querySelector('[type="submit"]');
            if (submitBtn) submitBtn.disabled = true;
            try {
                if (user.id && (!user.address || !user.phone)) {
                    await VendoraApi.put(`/users/${user.id}`, { address: ownAddress, phone: ownPhone });
                    user.address = ownAddress;
                    user.phone = ownPhone;
                    localStorage.setItem('loggedInUser', JSON.stringify(user));
                }
                const order = await VendoraStore.createOrder({
                    customer,
                    phone,
                    address,
                    paymentMethod,
                    cardLast4,
                    cardBrand,
                    email: user.email || ''
                });
                if (order) {
                    VendoraUI.toast(`Order placed! Ref: ${order.reference}`, 'success');
                    window.location.href = `/Vendora/templates/guest/receipt.html?order=${order.reference}`;
                }
            } catch (err) {
                if (submitBtn) submitBtn.disabled = false;
                VendoraUI.toast(err.message || 'Could not place order', 'warning');
            }
        });
    },

    async initReceipt() {
        const ref = new URLSearchParams(location.search).get('order');
        let order = ref ? VendoraStore.getOrder(ref) : null;
        if (!order && ref && VendoraStore.useApi) {
            try {
                order = await VendoraApi.get(`/orders/${encodeURIComponent(ref)}`);
            } catch { /* not found */ }
        }
        const el = document.getElementById('receiptContent');
        if (!el || !order) {
            if (el) el.innerHTML = '<p class="empty-state">Order not found. <a href="orders.html">View orders</a></p>';
            return;
        }
        el.innerHTML = `
            <div class="receipt-header">
                <p class="text-muted">Reference</p>
                <h2>${order.reference}</h2>
                <p>${VendoraStore.formatDate(order.createdAt)} · ${order.paymentMethod === 'cod' ? 'Cash on Delivery' : 'Card Payment'}</p>
            </div>
            <table class="cart-table">
                <thead><tr><th>Item</th><th>Qty</th><th>Amount</th></tr></thead>
                <tbody>${order.items.map(i => `<tr><td>${i.name}</td><td>${i.qty}</td><td>${VendoraStore.formatCurrency(i.price * i.qty)}</td></tr>`).join('')}</tbody>
            </table>
            <div class="summary-row"><span>Subtotal</span><strong>${VendoraStore.formatCurrency(order.subtotal)}</strong></div>
            <div class="summary-row"><span>Delivery</span><strong>${VendoraStore.formatCurrency(order.delivery)}</strong></div>
            <div class="total-row"><span>Total</span><strong>${VendoraStore.formatCurrency(order.total)}</strong></div>
            <p class="mt-2"><i class="fas fa-envelope"></i> Receipt emailed to ${order.phone || order.email || 'customer'}</p>
            <div class="form-actions mt-2">
                <a href="tracking.html?ref=${order.reference}" class="btn btn-secondary">Track Order</a>
                <a href="/Vendora/shop" class="btn btn-primary">Continue Shopping</a>
            </div>`;
    },

    initOrders(role) {
        const tbody = document.getElementById('ordersBody');
        if (!tbody) return;
        const orders = VendoraStore.getOrders();
        if (!orders.length) {
            tbody.innerHTML = '<tr><td colspan="6" class="empty-state">No orders yet.</td></tr>';
            return;
        }
        tbody.innerHTML = orders.map(o => `
            <tr>
                <td>${o.reference}</td>
                <td>${VendoraStore.formatDate(o.createdAt)}</td>
                <td>${(o.items || []).length} item(s)</td>
                <td>${VendoraUI.statusBadge(o.status)}</td>
                <td>${VendoraStore.formatCurrency(o.total)}</td>
                <td><a href="/Vendora/templates/guest/receipt.html?order=${o.reference}" class="btn btn-sm btn-secondary">View</a>
                    <a href="tracking.html?ref=${o.reference}" class="btn btn-sm btn-primary">Track</a></td>
            </tr>`).join('');
    },

    initTracking() {
        const form = document.getElementById('trackingForm');
        const result = document.getElementById('trackingResult');
        const prefill = new URLSearchParams(location.search).get('ref');
        if (prefill && document.getElementById('trackRef')) {
            document.getElementById('trackRef').value = prefill;
            this.renderTracking(prefill, result);
        }
        form?.addEventListener('submit', e => {
            e.preventDefault();
            const ref = document.getElementById('trackRef')?.value.trim();
            this.renderTracking(ref, result);
        });
    },

    async renderTracking(ref, container) {
        if (!container) return;
        let order = VendoraStore.getOrder(ref);
        if (!order && VendoraStore.useApi && ref) {
            try { order = await VendoraApi.get(`/orders/${encodeURIComponent(ref)}`); } catch { /* missing */ }
        }
        if (!order) {
            container.innerHTML = '<p class="error-banner">No order found for that reference.</p>';
            return;
        }
        container.innerHTML = `
            <div class="card mt-2">
                <h3>Order ${order.reference}</h3>
                <p>${order.customer} · ${order.address}</p>
                <div class="tracking-timeline">${order.tracking.map((t, i) => `
                    <div class="tracking-step${t.done ? ' done' : ''}${!t.done && order.tracking[i - 1]?.done ? ' active' : ''}">
                        <div class="tracking-dot"></div>
                        <div><strong>${t.label}</strong>${t.at ? `<br><small>${VendoraStore.formatDate(t.at)}</small>` : ''}</div>
                    </div>`).join('')}</div>
            </div>`;
    },

    async initNotifications() {
        const list = document.getElementById('notificationList');
        if (!list) return;
        const shell = document.querySelector('.app-shell');
        const role = shell?.dataset.app === 'admin' ? 'admin'
            : shell?.dataset.app === 'supplier' ? 'supplier'
            : shell?.dataset.app === 'agent' ? 'delivery'
            : 'customer';
        const items = await VendoraStore.loadNotifications(role);
        await VendoraStore.markAllRead(role);
        if (!items.length) {
            list.innerHTML = '<p class="empty-state">No notifications.</p>';
            return;
        }
        list.innerHTML = items.map(n => `
            <article class="notif-item${n.read ? '' : ' unread'}">
                <div class="notif-icon"><i class="fas fa-${n.type === 'order' ? 'shopping-bag' : n.type === 'partnership' ? 'handshake' : n.type === 'email_sim' ? 'envelope' : 'bell'}"></i></div>
                <div class="notif-content"><h4>${n.type.replace('_', ' ')}</h4><p>${n.message}</p><div class="notif-meta">${VendoraStore.formatDate(n.createdAt)}</div></div>
            </article>`).join('');
    },

    initProductDetail() {
        const id = new URLSearchParams(location.search).get('id');
        const p = id ? VendoraStore.getProduct(id) : null;
        const el = document.getElementById('productDetail');
        if (!el || !p) {
            if (el) el.innerHTML = '<p class="empty-state">Product not found.</p>';
            return;
        }
        el.innerHTML = `
            <div class="product-detail-grid">
                <img src="/Vendora/images/${p.image}" alt="${p.name}">
                <div>
                    <span class="badge">${p.category}</span>
                    <h1>${p.name}</h1>
                    <p class="product-price-lg">${VendoraStore.formatCurrency(p.price)}</p>
                    ${p.description ? `<p class="lead">${p.description}</p>` : ''}
                    <p class="text-muted">Supplier: ${p.supplier} · ${p.stock} in stock</p>
                    <div class="form-actions">
                        <input type="number" id="detailQty" value="1" min="1" max="${p.stock}" class="qty-input">
                        <button type="button" class="btn btn-primary add-to-cart" data-id="${p.id}">Add to Cart</button>
                        <a href="cart.html" class="btn btn-secondary">View Cart</a>
                    </div>
                </div>
            </div>`;
        VendoraUI.bindAddToCart(el);
    },

    initPartnershipApply() {
        const form = document.getElementById('partnershipApplyForm');
        if (!form) return;
        const typeSelect = form.querySelector('[name="type"]');
        const supplierFields = document.getElementById('supplierFields');
        const deliveryFields = document.getElementById('deliveryFields');

        const setSection = (section, active) => {
            if (!section) return;
            section.classList.toggle('hidden', !active);
            section.querySelectorAll('input, select, textarea').forEach(el => {
                el.disabled = !active;
                if (el.type === 'file' || el.dataset.alwaysRequired === 'true') el.required = active;
            });
        };
        ['businessName', 'registrationNo', 'bankName', 'accountNo', 'vehicleType', 'vehiclePlate', 'licenseNo'].forEach(id => {
            const el = document.getElementById(id);
            if (el) el.dataset.alwaysRequired = 'true';
        });
        const applyType = () => {
            const t = typeSelect?.value || 'supplier';
            setSection(supplierFields, t === 'supplier');
            setSection(deliveryFields, t === 'delivery');
        };
        typeSelect?.addEventListener('change', applyType);
        const preType = new URLSearchParams(location.search).get('type');
        const picker = document.getElementById('rolePicker');
        if (preType !== 'supplier' && preType !== 'delivery') {
            picker?.classList.remove('hidden');
            form.classList.add('hidden');
            return;
        }
        picker?.classList.add('hidden');
        form.classList.remove('hidden');
        if (typeSelect) typeSelect.value = preType;
        const title = document.querySelector('.section-title');
        if (title) title.textContent = preType === 'delivery' ? 'Delivery partner application' : 'Supplier application';
        applyType();

        form.addEventListener('submit', async e => {
            e.preventDefault();
            const status = document.getElementById('applyStatus');
            const phone = form.phone?.value.trim();
            const emergency = form.emergencyPhone?.value.trim();
            if (phone && emergency && phone === emergency) {
                VendoraUI.toast('Emergency phone must be different from your phone', 'warning');
                return;
            }
            if (!form.district?.value) {
                VendoraUI.toast('Select the district for your province', 'warning');
                return;
            }
            const missing = [...form.querySelectorAll('input[type="file"]')].filter(input => !input.disabled && input.required && !input.files?.length);
            if (missing.length) {
                VendoraUI.toast('Attach each required document in its own field', 'warning');
                return;
            }
            try {
                const entry = await VendoraStore.submitPartnership(new FormData(form));
                VendoraUI.toast('Application submitted.', 'success');
                const email = form.email?.value || '';
                form.reset();
                if (typeSelect) typeSelect.value = preType;
                applyType();
                if (status) status.innerHTML = `Reference ${entry.id.slice(0, 8).toUpperCase()} is pending review. The confirmation is in your <a href="/Vendora/templates/auth/inbox.html?email=${encodeURIComponent(email)}">Vendora inbox</a>.`;
            } catch (err) {
                VendoraUI.toast(err.message || 'Submit failed', 'warning');
            }
        });
    },

    initPartnershipRequests() {
        const tbody = document.getElementById('partnershipBody');
        if (!tbody) return;
        const esc = (value) => String(value ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
        const render = () => {
            const list = VendoraStore.getPartnerships();
            tbody.innerHTML = list.length ? list.map(p => `
                <tr data-id="${esc(p.id)}" data-status="${esc(p.status)}">
                    <td>${esc(p.name)}</td>
                    <td>${esc(p.type)}</td>
                    <td>${esc(p.email)}</td>
                    <td>${esc(p.city || '—')}</td>
                    <td>${VendoraUI.statusBadge(p.status)}</td>
                    <td>
                        <button type="button" class="btn btn-sm btn-secondary view-partner" data-id="${esc(p.id)}">View</button>
                        ${p.status === 'pending' ? `
                        <button type="button" class="btn btn-sm btn-primary approve-partner" data-id="${esc(p.id)}">Approve</button>
                        <button type="button" class="btn btn-sm btn-cancel reject-partner" data-id="${esc(p.id)}">Decline</button>` : ''}
                    </td>
                </tr>`).join('') : '<tr><td colspan="6">No applications yet</td></tr>';
        };
        const fileLinks = (p) => {
            const user = VendoraStore.getUser();
            const access = user?.token ? `?access=${encodeURIComponent(user.token)}` : '';
            const files = p.files || [];
            if (!files.length) return '<li>No files were stored with this application.</li>';
            return files.map(file => `<li><a href="/Vendora/api/partnerships/${encodeURIComponent(p.id)}/files/${encodeURIComponent(file.name)}${access}" target="_blank" rel="noopener">${esc(file.label)}</a></li>`).join('');
        };
        tbody.addEventListener('click', async (event) => {
            const button = event.target.closest('button');
            if (!button) return;
            const p = VendoraStore.getPartnership(button.dataset.id);
            if (!p) return;
            if (button.classList.contains('view-partner')) {
                VendoraUI.openModal(`Application — ${p.name}`, `
                    <p><strong>Type:</strong> ${esc(p.type)}</p>
                    <p><strong>Email:</strong> ${esc(p.email)} · <strong>Phone:</strong> ${esc(p.phone)}</p>
                    <p><strong>Location:</strong> ${esc(p.city)}, ${esc(p.district || '')}</p>
                    ${p.businessName ? `<p><strong>Business:</strong> ${esc(p.businessName)}</p>` : ''}
                    ${p.vehicle ? `<p><strong>Vehicle:</strong> ${esc(p.vehicle)}</p>` : ''}
                    ${p.details?.nic ? `<p><strong>NIC:</strong> ${esc(p.details.nic)}</p>` : ''}
                    ${p.details?.addressLine1 ? `<p><strong>Address:</strong> ${esc([p.details.addressLine1, p.details.city, p.details.district, p.details.province].filter(Boolean).join(', '))}</p>` : ''}
                    ${p.details?.registrationNo ? `<p><strong>Registration:</strong> ${esc(p.details.registrationNo)}</p>` : ''}
                    ${p.details?.bankName ? `<p><strong>Bank:</strong> ${esc(p.details.bankName)} ${esc(p.details.bankBranch || '')} · ${esc(p.details.accountNo || '')}</p>` : ''}
                    ${p.details?.licenseNo ? `<p><strong>Licence:</strong> ${esc(p.details.licenseNo)}</p>` : ''}
                    <p><strong>Notes:</strong> ${esc(p.notes || '—')}</p>
                    <p><strong>Attached files</strong></p>
                    <ul class="policy-list">${fileLinks(p)}</ul>`);
                return;
            }
            if (button.classList.contains('approve-partner')) {
                try {
                    const result = await VendoraStore.approvePartnership(button.dataset.id);
                    VendoraUI.openModal('Application approved', `
                        <p>The activation link is in the Vendora inbox for <strong>${esc(result.partnership.email)}</strong>${result.emailed ? ' and was emailed.' : '.'}</p>
                        <p><a href="${esc(result.link)}">Open the activation page</a></p>`);
                    render();
                } catch (err) {
                    VendoraUI.toast(err.message || 'Approve failed', 'warning');
                }
                return;
            }
            if (button.classList.contains('reject-partner')) {
                const id = button.dataset.id;
                VendoraUI.openModal(`Decline ${p.name}`, `
                    <p>The applicant is notified in the Vendora inbox.</p>
                    <label for="declineReason">Reason</label>
                    <textarea id="declineReason" rows="3" placeholder="Optional"></textarea>`, [
                    {
                        label: 'Decline application',
                        className: 'btn btn-cancel',
                        onClick: async () => {
                            const reason = document.getElementById('declineReason')?.value.trim() || '';
                            try {
                                await VendoraStore.rejectPartnership(id, reason);
                                VendoraUI.toast('Application declined and the applicant was notified.', 'info');
                                render();
                            } catch (err) {
                                VendoraUI.toast(err.message || 'Decline failed', 'warning');
                            }
                        }
                    }
                ]);
            }
        });
        render();
        VendoraApp.initFilterTabs('.filter-bar', '#partnershipBody tr');
    },

    async initAdminDashboard() {
        if (VendoraStore.useApi) {
            try { await VendoraStore.refreshFromApi(); } catch { /* keep cache */ }
        }
        const stats = VendoraStore.dashboardStats();
        const set = (sel, val) => {
            const el = document.querySelector(sel);
            if (el) el.textContent = val;
        };
        set('[data-stat="users"]', stats.users);
        set('[data-stat="suppliers"]', stats.suppliers);
        set('[data-stat="delivery"]', stats.delivery);
        set('[data-stat="orders"]', stats.orders);
        set('[data-stat="revenue"]', VendoraStore.formatCurrency(stats.revenue));
        set('[data-stat="lowStock"]', stats.lowStock);
        set('#users', stats.users);
        set('#suppliers', stats.suppliers);
        set('#delivery', stats.delivery);
        set('#orders', stats.orders);
        set('#revenue', VendoraStore.formatCurrency(stats.revenue));
        set('#lowStock', stats.lowStock);
        const recent = document.getElementById('recentOrdersBody');
        if (recent) {
            const orders = VendoraStore.getOrders().slice(0, 5);
            recent.innerHTML = orders.length ? orders.map(o => `
                <tr><td>${o.reference}</td><td>${o.customer}</td><td>${VendoraUI.statusBadge(o.status)}</td><td>${VendoraStore.formatCurrency(o.total)}</td></tr>
            `).join('') : '<tr><td colspan="4">No orders yet</td></tr>';
        }
    },

    initAgentDashboard() {
        const orders = VendoraStore.getOrders();
        const set = (name, value) => {
            const el = document.querySelector(`[data-stat="${name}"]`);
            if (el) el.textContent = value;
        };
        set('assigned', orders.filter(o => o.status !== 'delivered').length);
        set('shipped', orders.filter(o => o.status === 'shipped').length);
        set('delivered', orders.filter(o => o.status === 'delivered').length);
    },

    initSupplierDashboard() {
        const products = VendoraStore.getSupplierProducts();
        const restocks = VendoraStore.getRestockRequests();
        const set = (name, value) => {
            const el = document.querySelector(`[data-stat="${name}"]`);
            if (el) el.textContent = value;
        };
        set('skus', products.length);
        set('pendingRestock', restocks.filter(r => r.status === 'pending').length);
        set('units', products.reduce((sum, p) => sum + Number(p.stock || 0), 0));
    },

    initAdminOrders() {
        const tbody = document.getElementById('adminOrdersBody');
        if (!tbody) return;
        const agents = (VendoraStore._cache.users || []).filter(u => u.role === 'delivery');
        const loadUsers = async () => {
            if (!VendoraStore.useApi) return;
            try { VendoraStore._cache.users = await VendoraApi.get('/users'); } catch { VendoraStore._cache.users = []; }
        };
        const render = () => {
            const orders = VendoraStore.getOrders();
            const list = VendoraStore._cache.users?.filter(u => u.role === 'delivery') || agents;
            tbody.innerHTML = orders.length ? orders.map(o => `
                <tr>
                    <td>${o.reference}</td>
                    <td>${o.customer}</td>
                    <td>${o.phone || '—'}</td>
                    <td>${VendoraUI.statusBadge(o.status)}</td>
                    <td>${VendoraStore.formatCurrency(o.total)}</td>
                    <td>${o.assignedAgentName || 'Unassigned'}</td>
                    <td>
                        <select class="assign-agent" data-ref="${o.reference}">
                            <option value="">Assign courier</option>
                            ${list.map(a => `<option value="${a.id}" ${o.assignedAgentId === a.id ? 'selected' : ''}>${a.name}</option>`).join('')}
                        </select>
                    </td>
                    <td>
                        <select class="order-status" data-ref="${o.reference}">
                            ${['pending','confirmed','packed','shipped','delivered'].map(s =>
                                `<option value="${s}" ${o.status === s ? 'selected' : ''}>${s}</option>`).join('')}
                        </select>
                    </td>
                </tr>`).join('') : '<tr><td colspan="8" class="empty-state">No orders</td></tr>';
            tbody.querySelectorAll('.assign-agent').forEach(sel => {
                sel.addEventListener('change', async () => {
                    if (!sel.value) return;
                    try {
                        await VendoraStore.assignOrder(sel.dataset.ref, sel.value);
                        VendoraUI.toast('Courier assigned', 'success');
                        await VendoraStore.refreshFromApi();
                        render();
                    } catch (err) {
                        VendoraUI.toast(err.message || 'Assign failed', 'warning');
                    }
                });
            });
            tbody.querySelectorAll('.order-status').forEach(sel => {
                sel.addEventListener('change', async () => {
                    try {
                        await VendoraStore.updateOrderStatus(sel.dataset.ref, sel.value);
                        VendoraUI.toast('Status updated', 'success');
                        await VendoraStore.refreshFromApi();
                        render();
                    } catch (err) {
                        VendoraUI.toast(err.message || 'Update failed', 'warning');
                    }
                });
            });
        };
        loadUsers().then(render);
    },

    initAdminProducts() {
        const tbody = document.getElementById('adminProductsBody');
        if (!tbody) return;
        const paint = () => {
            const products = VendoraStore.getProducts();
            const low = products.filter(p => Number(p.stock) < 10).length;
            const categories = new Set(products.map(p => p.category).filter(Boolean)).size;
            const write = (name, value) => {
                const el = document.querySelector(`[data-stat="${name}"]`);
                if (el) el.textContent = value;
            };
            write('products', products.length);
            write('lowStock', low);
            write('categories', categories);
            tbody.innerHTML = products.map(p => `
                <tr>
                    <td><div class="product-cell"><img src="/Vendora/images/${p.image}" alt=""><span>${p.name}</span></div></td>
                    <td>${p.supplier}</td>
                    <td>${p.category}</td>
                    <td>${VendoraStore.formatCurrency(p.price)}</td>
                    <td>${p.stock}</td>
                    <td>${p.stock < 10 ? VendoraUI.statusBadge('pending') : VendoraUI.statusBadge('active')}</td>
                    <td>
                        <button type="button" class="btn btn-sm btn-secondary edit-product" data-id="${p.id}">Edit</button>
                        <button type="button" class="btn btn-sm btn-cancel delete-product" data-id="${p.id}">Remove</button>
                    </td>
                </tr>`).join('');
        };
        const openForm = (product) => {
            VendoraUI.openModal(product ? `Edit ${product.name}` : 'Add product', `
                <label>Name</label><input id="apName" value="${product?.name || ''}">
                <label>Price (Rs.)</label><input id="apPrice" type="number" min="0" value="${product?.price || ''}">
                <label>Stock</label><input id="apStock" type="number" min="0" value="${product?.stock ?? 0}">
                <label>Category</label><input id="apCategory" value="${product?.category || 'Skincare'}">
                <label>Supplier</label><input id="apSupplier" value="${product?.supplier || ''}">
                <label>Image file</label><input id="apImage" value="${product?.image || 'p-serum.jpg'}">
                <label>Description</label><textarea id="apDesc" rows="3">${product?.description || ''}</textarea>
                <label>Badge</label><input id="apBadge" value="${product?.badge || ''}" placeholder="new or sale">`, [
                {
                    label: product ? 'Save' : 'Add product',
                    className: 'btn btn-primary',
                    onClick: async () => {
                        try {
                            await VendoraStore.saveProduct({
                                name: document.getElementById('apName')?.value,
                                price: document.getElementById('apPrice')?.value,
                                stock: document.getElementById('apStock')?.value,
                                category: document.getElementById('apCategory')?.value,
                                supplier: document.getElementById('apSupplier')?.value,
                                image: document.getElementById('apImage')?.value,
                                badge: document.getElementById('apBadge')?.value,
                                description: document.getElementById('apDesc')?.value
                            }, product?.id);
                            VendoraUI.toast(product ? 'Product updated' : 'Product added', 'success');
                            paint();
                        } catch (err) {
                            VendoraUI.toast(err.message || 'Save failed', 'warning');
                        }
                    }
                }
            ]);
        };
        document.querySelector('.content-panel-head .btn-primary')?.addEventListener('click', () => openForm(null));
        tbody.addEventListener('click', async (event) => {
            const btn = event.target.closest('button');
            if (!btn) return;
            const product = VendoraStore.getProduct(btn.dataset.id);
            if (btn.classList.contains('edit-product') && product) openForm(product);
            if (btn.classList.contains('delete-product') && product && VendoraUI.confirm(`Remove ${product.name}?`)) {
                try {
                    await VendoraStore.deleteProduct(product.id);
                    paint();
                } catch (err) {
                    VendoraUI.toast(err.message || 'Remove failed', 'warning');
                }
            }
        });
        paint();
    },

    initAdminAgents() {
        const tbody = document.getElementById('agentsBody');
        if (!tbody) return;
        const agents = VendoraStore.getPartnerships().filter(p => p.type === 'delivery' && p.status !== 'rejected');
        const write = (name, value) => {
            const el = document.querySelector(`[data-stat="${name}"]`);
            if (el) el.textContent = value;
        };
        write('agents', agents.length);
        write('agentsAvailable', agents.filter(a => a.status === 'approved' || a.status === 'active').length);
        write('agentsBusy', agents.filter(a => a.status === 'busy' || a.status === 'on_delivery').length);
        tbody.innerHTML = agents.length ? agents.map(a => `
            <tr><td>${a.name}</td><td>${a.phone}</td><td>${a.city}</td><td>${a.vehicle || '—'}</td><td>${VendoraUI.statusBadge(a.status)}</td></tr>
        `).join('') : '<tr><td colspan="5">No agents registered</td></tr>';
    },

    initAdminSuppliers() {
        const tbody = document.getElementById('suppliersBody');
        if (!tbody) return;
        const suppliers = VendoraStore.getPartnerships().filter(p => p.type === 'supplier' && p.status !== 'rejected');
        const write = (name, value) => {
            const el = document.querySelector(`[data-stat="${name}"]`);
            if (el) el.textContent = value;
        };
        write('suppliersActive', suppliers.filter(s => s.status === 'approved' || s.status === 'active').length);
        write('suppliersPending', suppliers.filter(s => s.status === 'pending').length);
        tbody.innerHTML = suppliers.length ? suppliers.map(s => `
            <tr><td>${s.businessName || s.name}</td><td>${s.email}</td><td>${s.city}</td><td>${VendoraUI.statusBadge(s.status)}</td></tr>
        `).join('') : '<tr><td colspan="4">No suppliers</td></tr>';
    },

    initPurchaseOrders() {
        const tbody = document.getElementById('purchaseOrdersBody');
        const form = document.getElementById('purchaseOrderForm');
        const render = () => {
            const list = VendoraStore.getPurchaseOrders();
            tbody.innerHTML = list.length ? list.map(po => `
                <tr><td>${po.reference}</td><td>${po.productName}</td><td>${po.quantity}</td><td>${po.supplier}</td><td>${VendoraUI.statusBadge(po.status)}</td><td>${VendoraStore.formatDate(po.createdAt)}</td></tr>
            `).join('') : '<tr><td colspan="6">No purchase orders</td></tr>';
        };
        form?.addEventListener('submit', async e => {
            e.preventDefault();
            try {
                await VendoraStore.createPurchaseOrder({
                    productName: document.getElementById('poProduct')?.value,
                    quantity: parseInt(document.getElementById('poQty')?.value, 10),
                    supplier: document.getElementById('poSupplier')?.value,
                    total: parseFloat(document.getElementById('poTotal')?.value) || 0
                });
                VendoraUI.toast('Purchase order created', 'success');
                form.reset();
                render();
            } catch (err) {
                VendoraUI.toast(err.message || 'Failed', 'warning');
            }
        });
        render();
    },

    initDeliveries() {
        const tbody = document.getElementById('deliveriesBody');
        if (!tbody) return;
        const orders = VendoraStore.getOrders();
        const restocks = VendoraStore.getRestockRequests();
        const rows = [
            ...orders.map(o => ({ type: 'Customer Order', ref: o.reference, dest: o.address, status: o.status, at: o.createdAt })),
            ...restocks.map(r => ({ type: 'Restock', ref: r.id.slice(0, 8), dest: r.destination || 'Warehouse', status: r.status, at: r.createdAt }))
        ].sort((a, b) => new Date(b.at) - new Date(a.at));
        tbody.innerHTML = rows.length ? rows.map(r => `
            <tr><td>${r.type}</td><td>${r.ref}</td><td>${r.dest}</td><td>${VendoraUI.statusBadge(r.status)}</td><td>${VendoraStore.formatDate(r.at)}</td></tr>
        `).join('') : '<tr><td colspan="5">No deliveries scheduled</td></tr>';
    },

    initSupplierProducts() {
        const tbody = document.getElementById('supplierProductsBody');
        const form = document.getElementById('addProductForm');
        const render = () => {
            tbody.innerHTML = VendoraStore.getSupplierProducts().map(p => `
                <tr><td>${p.name}</td><td>${p.sku}</td><td>${VendoraStore.formatCurrency(p.price)}</td><td>${p.stock}</td><td>${VendoraUI.statusBadge(p.status)}</td></tr>
            `).join('');
        };
        form?.addEventListener('submit', async e => {
            e.preventDefault();
            try {
                await VendoraStore.addSupplierProduct({
                    name: document.getElementById('prodName')?.value,
                    sku: document.getElementById('prodSku')?.value,
                    price: parseFloat(document.getElementById('prodPrice')?.value),
                    stock: parseInt(document.getElementById('prodStock')?.value, 10)
                });
                VendoraUI.toast('Product added', 'success');
                form.reset();
                render();
            } catch (err) {
                VendoraUI.toast(err.message || 'Failed', 'warning');
            }
        });
        render();
    },

    initRestock() {
        const tbody = document.getElementById('restockBody');
        const form = document.getElementById('restockForm');
        const render = () => {
            tbody.innerHTML = VendoraStore.getRestockRequests().map(r => `
                <tr><td>${r.productName}</td><td>${r.quantity}</td><td>${r.destination || 'Main Warehouse'}</td><td>${VendoraUI.statusBadge(r.status)}</td><td>${VendoraStore.formatDate(r.createdAt)}</td></tr>
            `).join('') || '<tr><td colspan="5">No requests</td></tr>';
        };
        form?.addEventListener('submit', async e => {
            e.preventDefault();
            try {
                await VendoraStore.submitRestockRequest({
                    productName: document.getElementById('restockProduct')?.value,
                    quantity: parseInt(document.getElementById('restockQty')?.value, 10),
                    destination: document.getElementById('restockDest')?.value
                });
                VendoraUI.toast('Restock request submitted', 'success');
                form.reset();
                render();
            } catch (err) {
                VendoraUI.toast(err.message || 'Failed', 'warning');
            }
        });
        render();
    },

    initAssignments() {
        const tbody = document.getElementById('assignmentsBody');
        if (!tbody) return;
        const orders = VendoraStore.getOrders().filter(o => o.status !== 'delivered');
        const restocks = VendoraStore.getRestockRequests().filter(r => r.status === 'pending');
        const rows = [
            ...orders.map(o => ({ task: `Deliver order ${o.reference}`, address: o.address, priority: 'normal', status: o.status, reference: o.reference })),
            ...restocks.map(r => ({ task: `Restock: ${r.productName}`, address: r.destination || 'Warehouse', priority: 'high', status: r.status }))
        ];
        tbody.innerHTML = rows.length ? rows.map(r => `
            <tr><td>${r.task}</td><td>${r.address}</td><td>${r.priority}</td><td>${VendoraUI.statusBadge(r.status)}</td>
            <td>${r.reference ? `<button type="button" class="btn btn-sm btn-primary advance-order" data-ref="${r.reference}" data-status="${r.status}">Advance</button>` : ''}</td></tr>
        `).join('') : '<tr><td colspan="5">No active assignments</td></tr>';
        tbody.querySelectorAll('.advance-order').forEach(btn => {
            btn.addEventListener('click', async () => {
                const next = { pending: 'confirmed', confirmed: 'packed', packed: 'shipped', shipped: 'delivered' }[btn.dataset.status] || 'packed';
                try {
                    await VendoraStore.updateOrderStatus(btn.dataset.ref, next);
                    VendoraUI.toast(`Order is now ${next}`, 'success');
                    this.initAssignments();
                } catch (err) {
                    VendoraUI.toast(err.message || 'Could not update delivery', 'warning');
                }
            });
        });
    },

    initHomeUi() {
        const user = VendoraStore.getUser();
        const profileMenu = document.getElementById('profileMenu');
        const authLinks = document.getElementById('authLinks');
        const userNameEl = document.getElementById('userName');
        if (user?.name && profileMenu) {
            profileMenu.classList.remove('hidden');
            authLinks?.querySelectorAll('li:not(.site-nav__item--profile)').forEach(li => {
                const link = li.querySelector('a');
                if (link && /login|sign up|register/i.test(link.textContent)) li.classList.add('hidden');
            });
            if (userNameEl) userNameEl.textContent = user.name;
        }
    },

    async initCustomers() {
        const tbody = document.getElementById('customersBody');
        if (!tbody) return;
        let users = [];
        try {
            users = VendoraStore.useApi ? await VendoraApi.get('/users') : [];
        } catch {
            users = [];
        }
        if (!users.length && !VendoraStore.useApi) {
            tbody.innerHTML = '<tr><td colspan="5" class="empty-state">Run the server (<code>mvn spring-boot:run</code>) to load users from the database.</td></tr>';
            return;
        }
        tbody.innerHTML = users.map(u => `
            <tr data-role="${u.role}">
                <td>${u.name || '—'}</td>
                <td>${u.email}</td>
                <td>${u.phone || '—'}</td>
                <td>${VendoraUI.statusBadge(u.role === 'admin' ? 'active' : u.role === 'customer' ? 'confirmed' : 'pending')}</td>
                <td>${u.address || '—'}</td>
            </tr>`).join('');
        VendoraApp.initFilterTabs('#customerFilters', '#customersBody tr');
    },

    async initReports() {
        let report;
        try {
            report = VendoraStore.useApi
                ? await VendoraApi.get('/admin/reports')
                : null;
        } catch {
            report = null;
        }
        if (!report) {
            document.querySelectorAll('[data-report]').forEach(el => { el.textContent = '—'; });
            document.getElementById('categoryBreakdown').innerHTML = '<p class="text-muted">Start the backend to view live reports.</p>';
            document.getElementById('topSuppliers').innerHTML = '';
            return;
        }
        const set = (key, val) => {
            const el = document.querySelector(`[data-report="${key}"]`);
            if (el) el.textContent = val;
        };
        set('revenue', VendoraStore.formatCurrency(report.revenue));
        set('orders', report.orders);
        set('customers', report.customers);
        set('avg', VendoraStore.formatCurrency(report.avgOrderValue));
        const catEl = document.getElementById('categoryBreakdown');
        const cats = report.categoryBreakdown || {};
        catEl.innerHTML = Object.keys(cats).length
            ? Object.entries(cats).map(([k, v]) => `<p><strong>${k}</strong> — ${v} units</p>`).join('')
            : '<p class="text-muted">No sales data yet.</p>';
        const supEl = document.getElementById('topSuppliers');
        supEl.innerHTML = (report.topSuppliers || []).map((s, i) =>
            `<p>${i + 1}. ${s.name} — ${s.units} units in catalog</p>`).join('') || '<p class="text-muted">No supplier data.</p>';
    },

    async initProfile() {
        const form = document.getElementById('profileForm');
        if (!form) return;
        await VendoraStore.init();
        const session = VendoraStore.getUser();
        if (!session) {
            window.location.href = 'login.html';
            return;
        }
        let profile = session;
        if (VendoraStore.useApi && session.id) {
            try {
                profile = await VendoraApi.get(`/users/${encodeURIComponent(session.id)}`);
            } catch { /* use session */ }
        }
        const fill = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.value = val || '';
        };
        fill('name', profile.name);
        fill('email', profile.email);
        fill('phone', profile.phone);
        fill('address', profile.address);
        document.getElementById('displayRole').textContent = (profile.role || 'customer').toUpperCase();

        const inputs = form.querySelectorAll('#name, #phone, #address');
        const viewActions = document.getElementById('viewModeActions');
        const editActions = document.getElementById('editModeActions');
        const statusEl = document.getElementById('profileStatusMsg');

        const enableEdit = () => {
            inputs.forEach(i => i.readOnly = false);
            viewActions.classList.add('hidden');
            editActions.classList.remove('hidden');
        };
        const disableEdit = () => {
            inputs.forEach(i => i.readOnly = true);
            viewActions.classList.remove('hidden');
            editActions.classList.add('hidden');
        };

        document.getElementById('editBtn')?.addEventListener('click', enableEdit);
        document.getElementById('cancelEditBtn')?.addEventListener('click', disableEdit);
        document.getElementById('logoutBtn')?.addEventListener('click', () => {
            if (confirm('Log out?')) window.location.href = 'logout.html';
        });

        form.addEventListener('submit', async e => {
            e.preventDefault();
            if (!VendoraStore.useApi) {
                VendoraUI.toast('Profile saved locally (demo). Start server to persist.', 'info');
                disableEdit();
                return;
            }
            try {
                const updated = await VendoraApi.put(`/users/${encodeURIComponent(session.id)}`, {
                    name: document.getElementById('name').value,
                    phone: document.getElementById('phone').value,
                    address: document.getElementById('address').value
                });
                localStorage.setItem(VendoraStore.KEYS.user, JSON.stringify({ ...session, ...updated }));
                VendoraUI.toast('Profile updated', 'success');
                disableEdit();
            } catch (err) {
                statusEl.textContent = err.message || 'Could not save profile.';
            }
        });
    },

    async initConfirmRegistration() {
        const params = new URLSearchParams(location.search);
        const token = params.get('token');
        const valid = token ? await VendoraStore.validateToken(token) : null;
        const emailEl = document.getElementById('email');
        const form = document.getElementById('completeForm');
        const statusEl = document.getElementById('statusMsg');
        if (!token) {
            if (statusEl) statusEl.textContent = 'Open the activation link from your Vendora inbox.';
            form?.querySelector('button')?.setAttribute('disabled', 'true');
            return;
        }
        if (!valid) {
            if (statusEl) statusEl.textContent = 'This activation link is invalid or has expired. Ask Vendora to approve the application again.';
            form?.querySelector('button')?.setAttribute('disabled', 'true');
            return;
        }
        if (emailEl) emailEl.value = valid.email;
        form?.addEventListener('submit', async e => {
            e.preventDefault();
            const pw = document.getElementById('password')?.value;
            const cpw = document.getElementById('confirmPassword')?.value;
            if (pw !== cpw) { statusEl.textContent = 'Passwords do not match.'; return; }
            try {
                const user = await VendoraStore.activatePartner(token, pw);
                if (user) {
                    VendoraUI.toast('Account activated!', 'success');
                    const dest = user.role === 'delivery' ? '/Vendora/templates/agent/dashboard.html' : '/Vendora/templates/supplier/dashboard.html';
                    setTimeout(() => { window.location.href = dest; }, 1000);
                }
            } catch (err) {
                statusEl.textContent = err.message || 'Activation failed.';
            }
        });
    }
};

async function vendoraBoot() {
    await VendoraStore.init();
    if (typeof VendoraApp !== 'undefined') {
        VendoraApp.initShell();
        VendoraApp.initSiteChrome();
        VendoraApp.initProfileDropdown();
    }
    await VendoraPages.init();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => vendoraBoot().catch(console.error));
} else {
    vendoraBoot().catch(console.error);
}
