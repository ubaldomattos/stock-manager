// Inicialização: tema, menu lateral e roteamento por hash (#/pagina?parametros).

import { html, mount, loadingState } from './ui.js';
import { renderDashboard } from './pages/dashboard.js';
import { renderProducts } from './pages/products.js';
import { renderCategories } from './pages/categories.js';
import { renderMovements } from './pages/movements.js';
import { renderReports } from './pages/reports.js';

const routes = {
    '/dashboard': { title: 'Dashboard', render: renderDashboard },
    '/produtos': { title: 'Produtos', render: renderProducts },
    '/categorias': { title: 'Categorias', render: renderCategories },
    '/movimentacoes': { title: 'Movimentações', render: renderMovements },
    '/relatorios': { title: 'Relatórios', render: renderReports },
};
const DEFAULT_ROUTE = '/dashboard';

const view = document.getElementById('view');
const sidebar = document.getElementById('sidebar');
const backdrop = document.getElementById('backdrop');
const menuToggle = document.getElementById('menu-toggle');

function parseHash() {
    const hash = location.hash.replace(/^#/, '') || DEFAULT_ROUTE;
    const [path, query = ''] = hash.split('?');
    return { path, params: new URLSearchParams(query) };
}

async function navigate() {
    const { path, params } = parseHash();
    const route = routes[path];
    if (!route) {
        location.replace(`#${DEFAULT_ROUTE}`);
        return;
    }

    document.title = `${route.title} · Stock Manager`;
    document.getElementById('topbar-title').textContent = route.title;
    document.querySelectorAll('[data-route]').forEach((link) => {
        if (link.dataset.route === path) link.setAttribute('aria-current', 'page');
        else link.removeAttribute('aria-current');
    });
    setMenuOpen(false);

    // Cada navegação desenha em um contêiner novo. Se o usuário trocar de página antes de uma
    // requisição terminar, a página antiga desenha em um elemento já descartado, sem efeito na tela.
    const container = document.createElement('div');
    view.replaceChildren(container);
    mount(container, loadingState());
    try {
        await route.render(container, params);
    } catch (error) {
        mount(container, html`<div class="card empty">
            <p>Não foi possível carregar esta página.</p>
            <p class="muted">${error.message}</p>
        </div>`);
    }
}

// ---------- tema ----------

document.getElementById('theme-toggle').addEventListener('click', () => {
    const next = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
    document.documentElement.dataset.theme = next;
    try {
        localStorage.setItem('theme', next);
    } catch {
        // Armazenamento indisponível (ex.: navegação privada): o tema vale só para esta sessão.
    }
});

// ---------- menu em telas pequenas ----------

function setMenuOpen(open) {
    sidebar.classList.toggle('open', open);
    backdrop.hidden = !open;
    menuToggle.setAttribute('aria-expanded', String(open));
    menuToggle.setAttribute('aria-label', open ? 'Fechar menu' : 'Abrir menu');
}

menuToggle.addEventListener('click', () => setMenuOpen(!sidebar.classList.contains('open')));
backdrop.addEventListener('click', () => setMenuOpen(false));
document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape' && sidebar.classList.contains('open')) setMenuOpen(false);
});

window.addEventListener('hashchange', navigate);
navigate();
