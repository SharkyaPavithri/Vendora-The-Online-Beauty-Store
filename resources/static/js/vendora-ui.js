/* VendoraUI — toasts, product cards, status badges */
const VendoraUI = {
    toast(message, type = 'info') {
        let el = document.getElementById('vendora-toast');
        if (!el) {
            el = document.createElement('div');
            el.id = 'vendora-toast';
            el.className = 'vendora-toast';
            document.body.appendChild(el);
        }
        el.textContent = message;
        el.className = `vendora-toast vendora-toast--${type} vendora-toast--show`;
        clearTimeout(el._timer);
        el._timer = setTimeout(() => el.classList.remove('vendora-toast--show'), 3500);
    },

    confirm(message) {
        return window.confirm(message);
    },

    openModal(title, bodyHtml, actions = []) {
        let overlay = document.getElementById('vendora-modal');
        if (!overlay) {
            overlay = document.createElement('div');
            overlay.id = 'vendora-modal';
            overlay.className = 'vendora-modal-overlay';
            overlay.innerHTML = `
                <div class="vendora-modal card" role="dialog">
                    <div class="vendora-modal-header">
                        <h3 id="vendora-modal-title"></h3>
                        <button type="button" class="btn-icon" id="vendora-modal-close" aria-label="Close">&times;</button>
                    </div>
                    <div id="vendora-modal-body" class="vendora-modal-body"></div>
                    <div id="vendora-modal-actions" class="form-actions"></div>
                </div>`;
            document.body.appendChild(overlay);
            overlay.addEventListener('click', e => { if (e.target === overlay) this.closeModal(); });
            overlay.querySelector('#vendora-modal-close').addEventListener('click', () => this.closeModal());
        }
        overlay.querySelector('#vendora-modal-title').textContent = title;
        overlay.querySelector('#vendora-modal-body').innerHTML = bodyHtml;
        const actionsEl = overlay.querySelector('#vendora-modal-actions');
        actionsEl.innerHTML = '';
        actions.forEach(a => {
            const btn = document.createElement('button');
            btn.type = 'button';
            btn.className = a.className || 'btn btn-secondary';
            btn.textContent = a.label;
            btn.addEventListener('click', () => { a.onClick?.(); this.closeModal(); });
            actionsEl.appendChild(btn);
        });
        overlay.classList.add('vendora-modal-overlay--open');
    },

    closeModal() {
        document.getElementById('vendora-modal')?.classList.remove('vendora-modal-overlay--open');
    },

    productCard(p, basePath = '/Vendora/images/') {
        const badge = p.badge ? `<span class="product-badge badge-${p.badge}">${p.badge}</span>` : '';
        const href = p.detailUrl || `/Vendora/templates/guest/product.html?id=${p.id}`;
        const imgBase = basePath.endsWith('/') ? basePath : `${basePath}/`;
        return `
            <article class="product-card" data-id="${p.id}">
                <div class="product-image-container">
                    <a href="${href}"><img src="${imgBase}${p.image}" alt="${p.name}" loading="lazy"></a>
                    ${badge}
                </div>
                <div class="product-body">
                    <h3 class="product-name"><a href="${href}">${p.name}</a></h3>
                    ${p.description ? `<p class="product-desc">${p.description}</p>` : ''}
                    <p class="product-price">${VendoraStore.formatCurrency(p.price)}</p>
                    <button type="button" class="btn btn-primary btn-sm add-to-cart" data-id="${p.id}">Add to Cart</button>
                </div>
            </article>`;
    },

    bindAddToCart(root = document) {
        root.querySelectorAll('.add-to-cart').forEach(btn => {
            btn.addEventListener('click', () => {
                const qty = parseInt(document.getElementById('detailQty')?.value, 10) || 1;
                if (VendoraStore.addToCart(btn.dataset.id, qty)) {
                    VendoraUI.toast('Added to cart', 'success');
                    document.dispatchEvent(new CustomEvent('cart-updated'));
                }
            });
        });
    },

    statusBadge(status) {
        const map = { pending: 'warning', approved: 'success', rejected: 'danger', active: 'success', confirmed: 'success', delivered: 'success', packed: 'info', shipped: 'info' };
        return `<span class="badge badge-${map[status] || 'secondary'}">${status}</span>`;
    }
};
