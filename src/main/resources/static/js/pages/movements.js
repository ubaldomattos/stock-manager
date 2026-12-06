import { api, download } from '../api.js';
import {
    html, mount, pageHeader, emptyState, loadingState, typeBadge, options, toast, confirmDialog,
    formatInt, formatDate, formatDateTime, todayIso,
} from '../ui.js';
import { openMovementDialog } from './movement-dialog.js';

const PAGE_SIZE = 20;
const TYPES = [{ id: 'IN', name: 'Entradas' }, { id: 'OUT', name: 'Saídas' }];

export async function renderMovements(container, params) {
    const [products, categories] = await Promise.all([api.get('/api/products'), api.get('/api/categories')]);
    const state = { productId: params.get('productId') ?? '', categoryId: '', type: '', from: '', to: '', page: 0 };
    let current = null;
    const today = todayIso();

    mount(container, html`
        ${pageHeader('Movimentações', 'Entradas, saídas e histórico. Registros não podem ser editados nem excluídos.', html`
            <button type="button" class="btn btn-ghost" data-action="export">Exportar CSV</button>
            <button type="button" class="btn btn-success" data-action="entry">Registrar entrada</button>
            <button type="button" class="btn btn-danger-soft" data-action="exit">Registrar saída</button>`)}
        <section class="card">
            <form class="toolbar" data-filters>
                <div class="field">
                    <label for="m-product">Produto</label>
                    <select id="m-product" name="productId">
                        ${options(products, { selected: state.productId, placeholder: 'Todos', label: (p) => `${p.name} (${p.sku})` })}
                    </select>
                </div>
                <div class="field">
                    <label for="m-category">Categoria</label>
                    <select id="m-category" name="categoryId">${options(categories, { placeholder: 'Todas' })}</select>
                </div>
                <div class="field">
                    <label for="m-type">Tipo</label>
                    <select id="m-type" name="type">${options(TYPES, { placeholder: 'Todos' })}</select>
                </div>
                <div class="field">
                    <label for="m-from">De</label>
                    <input id="m-from" name="from" type="date" max="${today}">
                </div>
                <div class="field">
                    <label for="m-to">Até</label>
                    <input id="m-to" name="to" type="date" max="${today}">
                </div>
                <button type="reset" class="btn btn-ghost">Limpar filtros</button>
            </form>
            <div data-table>${loadingState()}</div>
            <nav class="pagination" data-pagination aria-label="Paginação"></nav>
        </section>`);

    const filtersForm = container.querySelector('[data-filters]');
    const tableBox = container.querySelector('[data-table]');
    const pagination = container.querySelector('[data-pagination]');

    const filters = () => ({
        productId: state.productId, categoryId: state.categoryId, type: state.type, from: state.from, to: state.to,
    });

    const refresh = async () => {
        if (state.from && state.to && state.from > state.to) {
            toast('A data inicial não pode ser posterior à data final.', 'error');
            return;
        }
        try {
            current = await api.get('/api/movements', { ...filters(), page: state.page, size: PAGE_SIZE });
            mount(tableBox, current.content.length ? movementTable(current.content) : emptyState('Nenhuma movimentação encontrada.'));
            renderPagination();
        } catch (error) {
            toast(error.message, 'error');
        }
    };

    const renderPagination = () => {
        if (current.totalElements === 0) {
            mount(pagination, '');
            return;
        }
        mount(pagination, html`
            <span>Página ${current.page + 1} de ${current.totalPages} · ${formatInt(current.totalElements)} registro(s)</span>
            <span class="pagination-buttons">
                <button type="button" class="btn btn-ghost btn-sm" data-page="${current.page - 1}" ${current.page === 0 ? html`disabled` : ''}>Anterior</button>
                <button type="button" class="btn btn-ghost btn-sm" data-page="${current.page + 1}" ${current.page + 1 >= current.totalPages ? html`disabled` : ''}>Próxima</button>
            </span>`);
    };

    const readFilters = () => {
        const data = new FormData(filtersForm);
        Object.assign(state, {
            productId: data.get('productId'), categoryId: data.get('categoryId'), type: data.get('type'),
            from: data.get('from'), to: data.get('to'), page: 0,
        });
        refresh();
    };

    filtersForm.addEventListener('submit', (event) => event.preventDefault());
    filtersForm.addEventListener('change', readFilters);
    // O evento "reset" ocorre antes de os campos serem limpos; lê os valores no ciclo seguinte.
    filtersForm.addEventListener('reset', () => setTimeout(readFilters));

    container.addEventListener('click', async (event) => {
        const pageButton = event.target.closest('[data-page]');
        if (pageButton) {
            state.page = Number(pageButton.dataset.page);
            refresh();
            return;
        }
        const button = event.target.closest('[data-action]');
        if (!button) return;

        switch (button.dataset.action) {
            case 'entry':
                openMovementDialog('IN', { productId: state.productId || undefined, onDone: refresh });
                break;
            case 'exit':
                openMovementDialog('OUT', { productId: state.productId || undefined, onDone: refresh });
                break;
            case 'reverse':
                await reverse(current.content.find((m) => m.id === Number(button.dataset.id)), refresh);
                break;
            case 'export':
                await exportCsv(button, filters());
                break;
            default:
        }
    });

    await refresh();
}

function movementTable(movements) {
    return html`
        <div class="table-wrap">
            <table class="table responsive">
                <thead>
                    <tr>
                        <th>Data</th><th>Produto</th><th>Tipo</th><th class="num">Qtd.</th><th class="num">Saldo após</th>
                        <th>Observação</th><th>Registrado em</th><th class="actions"><span class="sr-only">Ações</span></th>
                    </tr>
                </thead>
                <tbody>
                    ${movements.map((m) => html`
                        <tr>
                            <td data-label="Data">${formatDate(m.movementDate)}</td>
                            <td data-label="Produto"><div class="cell-title">${m.productName}</div><div class="cell-sub">${m.productSku}</div></td>
                            <td data-label="Tipo">
                                ${typeBadge(m.type)}
                                ${m.reversed ? html`<span class="badge badge-muted">Estornada</span>` : ''}
                            </td>
                            <td data-label="Qtd." class="num">${formatInt(m.quantity)}</td>
                            <td data-label="Saldo após" class="num">${formatInt(m.balanceAfter)}</td>
                            <td data-label="Observação" class="note-cell">${m.note}</td>
                            <td data-label="Registrado em"><span class="cell-sub">#${m.id} · ${formatDateTime(m.createdAt)}</span></td>
                            <td class="actions">
                                ${!m.reversed && !m.reversesId ? html`
                                    <button type="button" class="btn btn-ghost btn-sm" data-action="reverse" data-id="${m.id}">Estornar</button>` : ''}
                            </td>
                        </tr>`)}
                </tbody>
            </table>
        </div>`;
}

async function reverse(movement, onDone) {
    const opposite = movement.type === 'IN' ? 'saída' : 'entrada';
    const result = await confirmDialog({
        title: 'Estornar movimentação',
        message: html`
            <p>Será registrada uma <strong>${opposite}</strong> de <strong>${formatInt(movement.quantity)}</strong>
                unidade(s) de <strong>${movement.productName}</strong> para compensar a movimentação #${movement.id}.</p>
            <p class="hint">A movimentação original permanece no histórico. Cada movimentação só pode ser estornada uma vez.</p>`,
        confirmLabel: 'Estornar',
        danger: true,
        noteLabel: 'Motivo do estorno (opcional)',
    });
    if (!result) return;
    try {
        const reversal = await api.post(`/api/movements/${movement.id}/reversal`, { note: result.note || null });
        toast(`Estorno registrado. Novo saldo de ${movement.productName}: ${formatInt(reversal.balanceAfter)}.`);
        onDone();
    } catch (error) {
        toast(error.message, 'error');
    }
}

async function exportCsv(button, params) {
    if (params.from && params.to && params.from > params.to) {
        toast('A data inicial não pode ser posterior à data final.', 'error');
        return;
    }
    button.disabled = true;
    try {
        await download('/api/reports/movements.csv', params);
    } catch (error) {
        toast(error.message, 'error');
    } finally {
        button.disabled = false;
    }
}
