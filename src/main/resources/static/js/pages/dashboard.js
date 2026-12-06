import { api } from '../api.js';
import { html, raw, mount, pageHeader, emptyState, typeBadge, formatInt, formatMoney, formatDate } from '../ui.js';

export async function renderDashboard(container) {
    const data = await api.get('/api/dashboard');

    mount(container, html`
        ${pageHeader('Dashboard', 'Visão geral do estoque (somente produtos ativos)')}

        <section class="stats" aria-label="Indicadores">
            ${stat('Produtos ativos', formatInt(data.activeProducts))}
            ${stat('Categorias', formatInt(data.categories))}
            ${stat('Valor do estoque (custo)', formatMoney(data.stockValue))}
            ${stat('Estoque baixo', formatInt(data.lowStockCount), data.lowStockCount > 0)}
        </section>

        <div class="grid-2">
            <section class="card">
                <header class="card-header">
                    <h2>Produtos com estoque baixo</h2>
                    ${data.lowStockCount > 0 ? html`<a href="#/produtos?lowStock=true">Ver todos (${formatInt(data.lowStockCount)})</a>` : ''}
                </header>
                ${data.lowStockProducts.length ? lowStockTable(data.lowStockProducts) : emptyState('Nenhum produto com estoque baixo.')}
            </section>

            <section class="card">
                <header class="card-header">
                    <h2>Movimentações recentes</h2>
                    <a href="#/movimentacoes">Ver histórico</a>
                </header>
                ${data.recentMovements.length ? recentTable(data.recentMovements) : emptyState('Nenhuma movimentação registrada.')}
            </section>
        </div>`);
}

function stat(label, value, warning = false) {
    return html`
        <div class="card stat ${raw(warning ? 'stat-warning' : '')}">
            <div class="stat-label">${label}</div>
            <div class="stat-value">${value}</div>
        </div>`;
}

function lowStockTable(products) {
    return html`
        <div class="table-wrap">
            <table class="table responsive">
                <thead><tr><th>Produto</th><th class="num">Saldo</th><th class="num">Mínimo</th></tr></thead>
                <tbody>
                    ${products.map((p) => html`
                        <tr>
                            <td data-label="Produto"><div class="cell-title">${p.name}</div><div class="cell-sub">${p.sku}</div></td>
                            <td data-label="Saldo" class="num negative">${formatInt(p.quantity)}</td>
                            <td data-label="Mínimo" class="num">${formatInt(p.minStock)}</td>
                        </tr>`)}
                </tbody>
            </table>
        </div>`;
}

function recentTable(movements) {
    return html`
        <div class="table-wrap">
            <table class="table responsive">
                <thead><tr><th>Data</th><th>Produto</th><th>Tipo</th><th class="num">Qtd.</th><th class="num">Saldo após</th></tr></thead>
                <tbody>
                    ${movements.map((m) => html`
                        <tr>
                            <td data-label="Data">${formatDate(m.movementDate)}</td>
                            <td data-label="Produto"><div class="cell-title">${m.productName}</div><div class="cell-sub">${m.productSku}</div></td>
                            <td data-label="Tipo">${typeBadge(m.type)}</td>
                            <td data-label="Qtd." class="num">${formatInt(m.quantity)}</td>
                            <td data-label="Saldo após" class="num">${formatInt(m.balanceAfter)}</td>
                        </tr>`)}
                </tbody>
            </table>
        </div>`;
}
