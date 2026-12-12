/* VendoraApp — store nav, panel shell, footer */

const VendoraApp = {
    nav: {
        admin: [
            { page: 'dashboard', href: 'dashboard.html', icon: 'fa-gauge-high', label: 'Dashboard' },
            { page: 'customers', href: 'customers.html', icon: 'fa-users', label: 'Customers' },
            { page: 'agents', href: 'agents.html', icon: 'fa-motorcycle', label: 'Agents' },
            { page: 'suppliers', href: 'suppliers.html', icon: 'fa-store', label: 'Suppliers' },
            { page: 'products', href: 'products.html', icon: 'fa-box', label: 'Products' },
            { page: 'orders', href: 'orders.html', icon: 'fa-shopping-cart', label: 'Orders' },
            { page: 'purchase_orders', href: 'purchase_orders.html', icon: 'fa-file-invoice', label: 'Purchasing' },
            { page: 'deliveries', href: 'deliveries.html', icon: 'fa-truck', label: 'Deliveries' },
            { page: 'reports', href: 'reports.html', icon: 'fa-chart-line', label: 'Reports' },
            { page: 'partnership_requests', href: 'partnership_requests.html', icon: 'fa-user-check', label: 'Partnerships' },
            { page: 'notification', href: 'notification.html', icon: 'fa-bell', label: 'Notifications' }
        ],
        agent: [
            { page: 'dashboard', href: 'dashboard.html', icon: 'fa-gauge-high', label: 'Dashboard' },
            { page: 'assignments', href: 'assignments.html', icon: 'fa-list-check', label: 'Assignments' },
            { page: 'notification', href: 'notification.html', icon: 'fa-bell', label: 'Notifications' }
        ],
        supplier: [
            { page: 'dashboard', href: 'dashboard.html', icon: 'fa-gauge-high', label: 'Dashboard' },
            { page: 'my_products', href: 'my_products.html', icon: 'fa-boxes-stacked', label: 'My Products' },
            { page: 'restock', href: 'restock.html', icon: 'fa-dolly', label: 'Restock' },
            { page: 'notification', href: 'notification.html', icon: 'fa-bell', label: 'Notifications' }
        ]
    },

    guestLinks: [
        { page: 'shopping', href: '/Vendora/shop', label: 'Shop', icon: 'fa-bag-shopping' },
        { page: 'cart', href: '/Vendora/templates/guest/cart.html', label: 'Cart', icon: 'fa-cart-shopping' },
        { page: 'orders', href: '/Vendora/templates/guest/orders.html', label: 'Orders', icon: 'fa-receipt' },
        { page: 'tracking', href: '/Vendora/templates/guest/tracking.html', label: 'Tracking', icon: 'fa-location-dot' },
        { page: 'notification', href: '/Vendora/templates/guest/notification.html', label: 'Alerts', icon: 'fa-bell' }
    ],

    storeExtraLinks: [
        { page: 'about', href: '/Vendora/html/about.html', label: 'About', icon: 'fa-circle-info' },
        { page: 'faq', href: '/Vendora/html/faq.html', label: 'FAQ', icon: 'fa-circle-question' },
        { page: 'service', href: '/Vendora/html/service.html', label: 'Support', icon: 'fa-headset' }
    ],

    storeAuthLinks: [
        { page: 'login', href: '/Vendora/login', label: 'Login', icon: 'fa-right-to-bracket' },
        { page: 'register', href: '/Vendora/templates/auth/register.html', label: 'Sign up', icon: 'fa-user-plus' },
        { page: 'profile', href: '/Vendora/templates/auth/profile.html', label: 'Account', icon: 'fa-user' }
    ],

    panelBase(app) {
        return `/Vendora/templates/${app}`;
    },

    getUser() {
        try {
            return JSON.parse(localStorage.getItem('loggedInUser') || 'null');
        } catch {
            return null;
        }
    },

    initShell() {
        const shell = document.querySelector('.app-shell[data-app]');
        if (!shell) return;

        const app = shell.dataset.app;
        const page = shell.dataset.page || '';
        const items = this.nav[app] || [];
        const user = this.getUser();
        const required = { admin: 'admin', supplier: 'supplier', agent: 'delivery' }[app];
        if (required && (!user?.token || (user.role !== required && user.role !== 'admin'))) {
            const next = encodeURIComponent(location.pathname + location.search);
            window.location.href = `/Vendora/login?next=${next}`;
            return;
        }
        const base = this.panelBase(app);

        const sidebar = shell.querySelector('#appSidebar');
        if (sidebar) {
            sidebar.innerHTML = `
                <div class="sidebar-brand">
                    <img class="sidebar-brand__mark" src="/Vendora/images/Vendora-Logo.png" alt="">
                    <span class="sidebar-brand__text">
                        <span class="logo-name">Vendora</span>
                        <span class="logo-sub">${app.charAt(0).toUpperCase() + app.slice(1)} Panel</span>
                    </span>
                </div>
                <nav>
                    ${items.map(item => `
                        <a href="${base}/${item.href}" class="nav-item${page === item.page ? ' active' : ''}" aria-label="${item.label}">
                            <i class="fas ${item.icon}" aria-hidden="true"></i><span class="nav-label">${item.label}</span>
                        </a>
                    `).join('')}
                </nav>
                <div class="sidebar-footer">
                    <a href="/Vendora/templates/auth/profile.html" class="nav-item" aria-label="Profile"><i class="fas fa-user" aria-hidden="true"></i><span class="nav-label">Profile</span></a>
                    <a href="/Vendora/templates/auth/logout.html" class="nav-item" aria-label="Logout"><i class="fas fa-right-from-bracket" aria-hidden="true"></i><span class="nav-label">Logout</span></a>
                </div>
            `;
        }

        const topbar = shell.querySelector('#appTopbar');
        if (topbar) {
            const title = document.title.split('|').pop()?.trim() || 'Dashboard';
            topbar.innerHTML = `
                <div class="app-topbar-title">${title}</div>
                <div class="app-topbar-actions">
                    <span class="topbar-pill"><i class="fas fa-user"></i> ${user?.name || 'User'}</span>
                    <a href="${base}/notification.html" class="topbar-pill"><span class="badge-dot"></span> Alerts</a>
                </div>
            `;
        }
    },

    initStoreNav() {
        document.querySelectorAll('#siteHeader, #guestHeader').forEach(el => this.renderStoreNav(el));
    },

    initGuestHeader() {
        this.initSiteChrome();
    },

    initSiteChrome() {
        this.initStoreNav();
        this.initSiteFooter();
        this.initApiBanner();
    },

    initApiBanner() {
        if (typeof VendoraStore === 'undefined' || VendoraStore.useApi) return;
        let bar = document.getElementById('vendora-api-banner');
        if (!bar) {
            bar = document.createElement('div');
            bar.id = 'vendora-api-banner';
            bar.className = 'vendora-api-banner';
            bar.setAttribute('role', 'status');
            const anchor = document.querySelector('#siteHeader, #guestHeader');
            if (anchor) {
                anchor.appendChild(bar);
            } else {
                document.body.insertBefore(bar, document.body.firstChild);
            }
        }
        bar.innerHTML = '<p><strong>Server offline.</strong> Run <code>mvn spring-boot:run</code> and open <a href="/Vendora/">http://localhost:8080/Vendora</a> for live catalog, login, and checkout.</p>';
    },

    initSiteFooter() {
        document.querySelectorAll('#siteFooter, footer.footer').forEach(el => {
            if (el.closest('.app-shell')) return;
            el.id = 'siteFooter';
            el.className = 'site-footer footer';
            this.renderSiteFooter(el);
        });
    },

    renderSiteFooter(footer) {
        footer.innerHTML = `
            <div class="footer-grid">
                <div class="footer-subscribe">
                    <h4>Subscribe</h4>
                    <p>Beauty tips, product updates, and offers from Vendora.</p>
                    <form id="subscribeForm" class="subscribe-input" novalidate>
                        <label for="subscribeEmail" class="sr-only">Email</label>
                        <input type="email" id="subscribeEmail" name="email" placeholder="Email" required autocomplete="email">
                        <label for="subscribePhone" class="sr-only">Phone</label>
                        <input type="tel" id="subscribePhone" name="phone" placeholder="Phone" required autocomplete="tel" inputmode="tel">
                        <button type="submit" class="btn btn-primary">Subscribe</button>
                    </form>
                    <div class="social-icons">
                        <a href="https://facebook.com" target="_blank" rel="noopener noreferrer" aria-label="Facebook"><i class="fa-brands fa-facebook-f" aria-hidden="true"></i></a>
                        <a href="https://youtube.com" target="_blank" rel="noopener noreferrer" aria-label="YouTube"><i class="fa-brands fa-youtube" aria-hidden="true"></i></a>
                        <a href="https://instagram.com" target="_blank" rel="noopener noreferrer" aria-label="Instagram"><i class="fa-brands fa-instagram" aria-hidden="true"></i></a>
                        <a href="https://tiktok.com" target="_blank" rel="noopener noreferrer" aria-label="TikTok"><i class="fa-brands fa-tiktok" aria-hidden="true"></i></a>
                    </div>
                </div>
                <div>
                    <h4>Shop</h4>
                    <a href="/Vendora/shop">All products</a>
                    <a href="/Vendora/shop?q=skincare">Skincare</a>
                    <a href="/Vendora/shop?q=cosmetics">Cosmetics</a>
                    <a href="/Vendora/shop?q=haircare">Hair care</a>
                    <a href="/Vendora/shop?q=bodycare">Body care</a>
                </div>
                <div>
                    <h4>Company</h4>
                    <a href="/Vendora/html/about.html">About</a>
                    <a href="/Vendora/html/faq.html">FAQ</a>
                    <a href="/Vendora/html/feedback.html">Community feedback</a>
                    <a href="/Vendora/html/service.html">Contact &amp; support</a>
                </div>
                <div>
                    <h4>Account</h4>
                    <a href="/Vendora/templates/auth/login.html">Sign in</a>
                    <a href="/Vendora/templates/auth/register.html">Create account</a>
                    <a href="/Vendora/templates/guest/tracking.html">Track order</a>
                    <a href="/Vendora/templates/partnership/apply.html">Partner with us</a>
                </div>
            </div>
            <div class="footer-bottom">
                <p class="footer-bottom__copy">© ${new Date().getFullYear()} Vendora · The Online Beauty Store</p>
                <p class="footer-legal-links">
                    <a href="/Vendora/html/terms.html">Terms</a>
                    <span class="footer-legal-sep" aria-hidden="true">·</span>
                    <a href="/Vendora/html/privacy.html">Privacy</a>
                    <span class="footer-legal-sep" aria-hidden="true">·</span>
                    <a href="/Vendora/html/cookies.html">Cookies</a>
                </p>
                <p class="footer-bottom__support">Need help? <a href="/Vendora/html/service.html">Contact support</a></p>
            </div>`;

        footer.querySelector('#subscribeForm')?.addEventListener('submit', (e) => {
            e.preventDefault();
            const form = e.target;
            if (!form.checkValidity()) {
                form.reportValidity();
                return;
            }
            if (typeof VendoraUI !== 'undefined') VendoraUI.toast('Thanks — you are subscribed!', 'success');
            form.reset();
        });
    },

    renderStoreNav(header) {
        if (!header) return;

        const isHome = header.id === 'siteHeader';
        const user = this.getUser();

        const searchBlock = isHome
            ? `<form class="site-search header-search" id="indexSearchForm" role="search">
                <label for="productSearch" class="sr-only">Search products</label>
                <input type="search" id="productSearch" class="site-search__input search-input" placeholder="Search in Vendora" autocomplete="off">
                <button type="submit" class="search-btn" aria-label="Search"><i class="fas fa-search"></i></button>
               </form>`
            : `<form class="site-search header-search" data-guest-search role="search">
                <label for="guestProductSearch" class="sr-only">Search products</label>
                <input type="search" id="guestProductSearch" name="q" class="site-search__input search-input" placeholder="Search in Vendora" autocomplete="off">
                <button type="submit" class="search-btn" aria-label="Search"><i class="fas fa-search" aria-hidden="true"></i></button>
               </form>`;

        const accountBlock = user && user.name
            ? `<li class="site-nav__item site-nav__item--profile" id="profileMenu">
                <button type="button" class="profile-trigger site-header__top-link" id="profileTrigger">
                    <span class="user-name" id="userName">${user.name}</span>
                </button>
                <div class="dropdown hidden" id="dropdownMenu">
                    <a href="/Vendora/templates/auth/profile.html">View profile</a>
                    <a href="/Vendora/templates/guest/orders.html">Orders</a>
                    <a href="/Vendora/templates/auth/update_password.html">Change password</a>
                    <a href="/Vendora/templates/auth/logout.html">Logout</a>
                </div>
               </li>`
            : `<li><a class="site-header__top-link" href="/Vendora/login">Login</a></li>
               <li><a class="site-header__top-link" href="/Vendora/templates/auth/register.html">Sign up</a></li>`;

        header.className = 'site-header header-grid';
        header.innerHTML = `
            <div class="site-header__top">
                <div class="site-header__top-inner">
                    <ul class="site-header__top-nav" id="authLinks">
                        <li><a class="site-header__top-link" href="/Vendora/templates/partnership/apply.html?type=supplier">Become a seller</a></li>
                        <li><a class="site-header__top-link" href="/Vendora/html/service.html">Help &amp; Support</a></li>
                        ${accountBlock}
                    </ul>
                </div>
            </div>
            <div class="site-header__main">
                <div class="site-header__inner">
                    <a class="site-brand logo" href="/Vendora/">
                        <img class="site-brand__mark" src="/Vendora/images/Vendora-Logo.png" alt="">
                        <span class="site-brand__name">Vendora</span>
                    </a>
                    <div class="site-header__tools">
                        ${searchBlock}
                        <div class="site-header__icons site-header__icons--desktop">
                            <a href="/Vendora/templates/guest/cart.html" class="icon-btn" aria-label="Cart">
                                <i class="fas fa-cart-shopping"></i>
                                <span class="cart-badge" data-cart-count style="display:none">0</span>
                            </a>
                        </div>
                    </div>
                </div>
            </div>
        `;

        header.querySelector('[data-guest-search]')?.addEventListener('submit', (e) => {
            e.preventDefault();
            const q = e.target.querySelector('input')?.value?.trim();
            window.location.href = q ? `/Vendora/shop?q=${encodeURIComponent(q)}` : '/Vendora/shop';
        });

    },

    initProfileDropdown() {
        const trigger = document.getElementById('profileTrigger');
        const menu = document.getElementById('dropdownMenu');
        if (!trigger || !menu) return;

        trigger.addEventListener('click', (e) => {
            e.stopPropagation();
            menu.classList.toggle('hidden');
        });

        document.addEventListener('click', () => menu.classList.add('hidden'));

        const user = this.getUser();
        if (user?.name) {
            const nameEl = document.getElementById('userName');
            if (nameEl) nameEl.textContent = user.name;
        }
    },

  initFilterTabs(containerSelector, itemSelector) {
        const container = document.querySelector(containerSelector);
        if (!container) return;

        if (container.dataset.filterBound === 'true') return;
        container.dataset.filterBound = 'true';
        const buttons = container.querySelectorAll('button[data-filter]');

        buttons.forEach(btn => {
            btn.addEventListener('click', () => {
                buttons.forEach(b => b.classList.remove('active'));
                btn.classList.add('active');
                const filter = (btn.dataset.filter || 'all').toLowerCase();
                document.querySelectorAll(itemSelector).forEach(item => {
                    const values = [item.dataset.filter, item.dataset.role, item.dataset.status]
                        .filter(Boolean)
                        .map(value => value.toLowerCase());
                    const show = filter === 'all'
                        || values.includes(filter)
                        || (filter === 'approved' && values.includes('active'));
                    item.style.display = show ? '' : 'none';
                });
            });
        });
    },

    formatCurrency(amount) {
        return `Rs. ${Number(amount).toLocaleString('en-LK')}`;
    },

    formatDate(dateString) {
        return new Date(dateString).toLocaleString('en-LK', {
            year: 'numeric', month: 'short', day: 'numeric',
            hour: '2-digit', minute: '2-digit'
        });
    },

    initMobileChrome() {
        /* Desktop-only — no mobile nav or drawer behavior */
    }
};
