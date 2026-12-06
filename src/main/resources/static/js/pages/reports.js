import { api, download } from '../api.js';
import {
    html, raw, mount, pageHeader, emptyState, loadingState, options, toast,
    formatInt, formatMoney, todayIso, firstDayOfMonthIso,
} from '../ui.js';

const TYPES = [{ id: 'IN', name: 'Entradas' }, { id: 'OUT', name: 'Saídas' }];
const STATUSES = [{ id: 'true', name: 'Ativos' }, { id: 'false', name: 'Inativos' }];

export async function renderReports(container) {
    const [products, categories] = await Promise.all([api.get('/api/products'), api.get('/api/categories')]);
    const today = todayIso();
    const productOptions = (placeholder) => options(products, { placeholder, label: (p) => `${p.name} (${p.sku})` });
    const categoryOptions = (placeholder) => options(categories, { placeholder });

    mount(container, html`
        ${pageHeader('Relatórios', 'Consultas por produto, categoria e período, e exportação em CSV')}

        <section class="card">
            <header class="card-header">
                <h2>Resumo de movimentações</h2>
                <p class="muted">Entradas e saídas por produto no período.</p>
            </header>
            <form class="toolbar" data-summary-form novalidate>
                <div class="field"><label for="r-product">Produto</label><select id="r-product" name="productId">${productOptions('Todos')}</select></div>
                <div class="field"><label for="r-category">Categoria</label><select id="r-category" name="categoryId">${categoryOptions('Todas')}</select></div>
                <div class="field"><label for="r-from">De</label><input id="r-from" name="from" type="date" max="${today}" value="${firstDayOfMonthIso()}"></div>
                <div class="field"><label for="r-to">Até</label><input id="r-to" name="to" type="date" max="${today}" value="${today}"></div>
                <button type="submit" class="btn btn-primary">Gerar</button>
            </form>
            <div data-summary>${loadingState()}</div>
        </section>

        <section class="card">
            <header class="card-header">
                <h2>Estoque por categoria</h2>
                <p class="muted">Somente produtos ativos. Valor calculado pelo preço de custo.</p>
            </header>
            <div data-by-category>${loadingState()}</div>
        </section>

        <section class="card">
            <header class="card-header"><h2>Exportar CSV</h2><p class="muted">Arquivos prontos para abrir no Excel.</p></header>
            <div class="grid-2">
                <form data-export="products" novalidate>
                    <h3>Produtos</h3>
                    <div class="toolbar">
                        <div class="field"><label for="ep-category">Categoria</label><select id="ep-category" name="categoryId">${categoryOptions('Todas')}</select></div>
                        <div class="field"><label for="ep-status">Situação</label><select id="ep-status" name="active">${options(STATUSES, { placeholder: 'Todas' })}</select></div>
                        <label class="checkbox"><input type="checkbox" name="lowStock" value="true"> Só estoque baixo</label>
                    </div>
                    <button type="submit" class="btn btn-ghost">Baixar CSV de produtos</button>
                </form>
                <form data-export="movements" novalidate>
                    <h3>Movimentações</h3>
                    <div class="toolbar">
                        <div class="field"><label for="em-product">Produto</label><select id="em-product" name="productId">${productOptions('Todos')}</select></div>
                        <div class="field"><label for="em-category">Categoria</label><select id="em-category" name="categoryId">${categoryOptions('Todas')}</select></div>
                        <div class="field"><label for="em-type">Tipo</label><select id="em-type" name="type">${options(TYPES, { placeholder: 'Todos' })}</select></div>
                        <div class="field"><label for="em-from">De</label><input id="em-from" name="from" type="date" max="${today}"></div>
                        <div class="field"><label for="em-to">Até</label><input id="em-to" name="to" type="date" max="${today}"></div>
                    </div>
                    <button type="submit" class="btn btn-ghost">Baixar CSV de movimentações</button>
                </form>
            </div>
        </section>`);

    const summaryForm = container.querySelector('[data-summary-form]');
    const summaryBox = container.querySelector('[data-summary]');

    const loadSummary = async () => {
        const params = Object.fromEntries(new FormData(summaryForm));
        if (!validPeriod(params)) return;
        mount(summaryBox, loadingState());
        try {
            const rows = await api.get('/api/reports/movement-summary', params);
            mount(summaryBox, rows.length ? summaryTable(rows) : emptyState('Nenhuma movimentação no período selecionado.'));
        } catch (error) {
            mount(summaryBox, '');
            toast(error.message, 'error');
        }
    };

    summaryForm.addEventListener('submit', (event) => {
        event.preventDefault();
        loadSummary();
    });

    container.querySelectorAll('[data-export]').forEach((form) => {
        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            const params = Object.fromEntries(new FormData(form));
            if (!validPeriod(params)) return;
            const button = form.querySelector('[type="submit"]');
            button.disabled = true;
            try {
                await download(`/api/reports/${form.dataset.export}.csv`, params);
            } catch (error) {
                toast(error.message, 'error');
            } finally {
                button.disabled = false;
            }
        });
    });

    await Promise.all([loadSummary(), loadStockByCategory(container.querySelector('[data-by-category]'))]);
}

function validPeriod({ from, to }) {
    if (from && to && from > to) {
        toast('A data inicial não pode ser posterior à data final.', 'error');
        return false;
    }
    return true;
}

function signed(value) {
    if (value > 0) return html`<span class="positive">+${formatInt(value)}</span>`;
    if (value < 0) return html`<span class="negative">${formatInt(value)}</span>`;
    return formatInt(0);
}

function summaryTable(rows) {
    const totalIn = rows.reduce((sum, r) => sum + r.totalIn, 0);
    const totalOut = rows.reduce((sum, r) => sum + r.totalOut, 0);
    const totalCount = rows.reduce((sum, r) => sum + r.movementCount, 0);
    return html`
        <div class="table-wrap">
            <table class="table responsive">
                <thead>
                    <tr>
                        <th>Produto</th><th>Categoria</th><th class="num">Entradas</th><th class="num">Saídas</th>
                        <th class="num">Variação</th><th class="num">Movimentações</th><th class="num">Saldo atual</th>
                    </tr>
                </thead>
                <tbody>
                    ${rows.map((r) => html`
                        <tr>
                            <td data-label="Produto"><div class="cell-title">${r.productName}</div><div class="cell-sub">${r.productSku}</div></td>
                            <td data-label="Categoria">${r.categoryName}</td>
                            <td data-label="Entradas" class="num">${formatInt(r.totalIn)}</td>
                            <td data-label="Saídas" class="num">${formatInt(r.totalOut)}</td>
                            <td data-label="Variação" class="num">${signed(r.net)}</td>
                            <td data-label="Movimentações" class="num">${formatInt(r.movementCount)}</td>
                            <td data-label="Saldo atual" class="num">${formatInt(r.currentQuantity)}</td>
                        </tr>`)}
                </tbody>
                <tfoot>
                    <tr>
                        <td data-label="Total" colspan="2">Total</td>
                        <td data-label="Entradas" class="num">${formatInt(totalIn)}</td>
                        <td data-label="Saídas" class="num">${formatInt(totalOut)}</td>
                        <td data-label="Variação" class="num">${signed(totalIn - totalOut)}</td>
                        <td data-label="Movimentações" class="num">${formatInt(totalCount)}</td>
                        <td>${raw('')}</td>
                    </tr>
                </tfoot>
            </table>
        </div>`;
}

async function loadStockByCategory(box) {
    try {
        const rows = await api.get('/api/reports/stock-by-category');
        if (!rows.length) {
            mount(box, emptyState('Nenhuma categoria cadastrada.'));
            return;
        }
        const totalProducts = rows.reduce((sum, r) => sum + r.activeProducts, 0);
        const totalUnits = rows.reduce((sum, r) => sum + r.totalUnits, 0);
        // Soma feita em centavos inteiros para não acumular erro de ponto flutuante na exibição.
        const totalCents = rows.reduce((sum, r) => sum + Math.round(Number(r.stockValue) * 100), 0);
        mount(box, html`
            <div class="table-wrap">
                <table class="table responsive">
                    <thead><tr><th>Categoria</th><th class="num">Produtos ativos</th><th class="num">Unidades</th><th class="num">Valor (custo)</th></tr></thead>
                    <tbody>
                        ${rows.map((r) => html`
                            <tr>
                                <td data-label="Categoria" class="cell-title">${r.categoryName}</td>
                                <td data-label="Produtos ativos" class="num">${formatInt(r.activeProducts)}</td>
                                <td data-label="Unidades" class="num">${formatInt(r.totalUnits)}</td>
                                <td data-label="Valor (custo)" class="num">${formatMoney(r.stockValue)}</td>
                            </tr>`)}
                    </tbody>
                    <tfoot>
                        <tr>
                            <td data-label="Total">Total</td>
                            <td data-label="Produtos ativos" class="num">${formatInt(totalProducts)}</td>
                            <td data-label="Unidades" class="num">${formatInt(totalUnits)}</td>
                            <td data-label="Valor (custo)" class="num">${formatMoney(totalCents / 100)}</td>
                        </tr>
                    </tfoot>
                </table>
            </div>`);
    } catch (error) {
        mount(box, '');
        toast(error.message, 'error');
    }
}
