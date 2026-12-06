import { api, download } from '../api.js';
import {
    html, raw, mount, pageHeader, emptyState, loadingState, statusBadge, field, options, toast,
    openFormDialog, confirmDialog, formatInt, formatMoney, debounce,
} from '../ui.js';
import { openMovementDialog } from './movement-dialog.js';

const SKU_PATTERN = String.raw`\s*[A-Za-z0-9._\/\-]*\s*`;

export async function renderProducts(container, params) {
    const categories = await api.get('/api/categories');
    const state = {
        search: params.get('search') ?? '',
        categoryId: params.get('categoryId') ?? '',
        status: { true: 'active', false: 'inactive' }[params.get('active')] ?? '',
        lowStock: params.get('lowStock') === 'true',
    };
    let products = [];

    mount(container, html`
        ${pageHeader('Produtos', 'Cadastro, saldos e situação', html`
            <button type="button" class="btn btn-ghost" data-action="export">Exportar CSV</button>
            <button type="button" class="btn btn-primary" data-action="new">Novo produto</button>`)}
        <section class="card">
            <form class="toolbar" role="search" data-filters>
                <div class="field">
                    <label for="p-search">Buscar</label>
                    <input id="p-search" name="search" type="search" placeholder="Nome ou SKU" value="${state.search}">
                </div>
                <div class="field">
                    <label for="p-category">Categoria</label>
                    <select id="p-category" name="categoryId">${options(categories, { selected: state.categoryId, placeholder: 'Todas' })}</select>
                </div>
                <div class="field">
                    <label for="p-status">Situação</label>
                    <select id="p-status" name="status">
                        ${options([{ id: 'active', name: 'Ativos' }, { id: 'inactive', name: 'Inativos' }],
                            { selected: state.status, placeholder: 'Todas' })}
                    </select>
                </div>
                <label class="checkbox"><input type="checkbox" name="lowStock" ${raw(state.lowStock ? 'checked' : '')}> Só estoque baixo</label>
            </form>
            <div data-table>${loadingState()}</div>
        </section>`);

    const filtersForm = container.querySelector('[data-filters]');
    const tableBox = container.querySelector('[data-table]');

    const query = () => ({
        search: state.search.trim(),
        categoryId: state.categoryId,
        active: { active: true, inactive: false }[state.status],
        lowStock: state.lowStock || undefined,
    });

    const refresh = async () => {
        try {
            products = await api.get('/api/products', query());
            const filtered = Object.values(query()).some((v) => v !== undefined && v !== '');
            mount(tableBox, products.length ? productTable(products) : emptyState(filtered
                ? 'Nenhum produto encontrado com esses filtros.'
                : 'Nenhum produto cadastrado ainda.'));
        } catch (error) {
            toast(error.message, 'error');
        }
    };

    filtersForm.addEventListener('submit', (event) => event.preventDefault());
    filtersForm.addEventListener('input', debounce(() => {
        const data = new FormData(filtersForm);
        state.search = data.get('search');
        state.categoryId = data.get('categoryId');
        state.status = data.get('status');
        state.lowStock = data.has('lowStock');
        refresh();
    }));

    container.addEventListener('click', async (event) => {
        const button = event.target.closest('[data-action]');
        if (!button) return;
        const product = products.find((p) => p.id === Number(button.dataset.id));

        switch (button.dataset.action) {
            case 'new':
                if (!categories.length) {
                    toast('Cadastre uma categoria antes de cadastrar produtos.', 'warning');
                    location.hash = '#/categorias';
                    return;
                }
                openProductDialog(categories, null, refresh);
                break;
            case 'edit':
                openProductDialog(categories, product, refresh);
                break;
            case 'entry':
                openMovementDialog('IN', { productId: product.id, onDone: refresh });
                break;
            case 'exit':
                openMovementDialog('OUT', { productId: product.id, onDone: refresh });
                break;
            case 'toggle':
                await toggleStatus(product, refresh);
                break;
            case 'delete':
                await deleteProduct(product, refresh);
                break;
            case 'export':
                await exportCsv(button, query());
                break;
            default:
        }
    });

    await refresh();
}

function productTable(products) {
    return html`
        <div class="table-wrap">
            <table class="table responsive">
                <thead>
                    <tr>
                        <th>Produto</th><th>Categoria</th><th class="num">Saldo</th><th class="num">Mínimo</th>
                        <th class="num">Custo</th><th class="num">Venda</th><th>Situação</th>
                        <th class="actions"><span class="sr-only">Ações</span></th>
                    </tr>
                </thead>
                <tbody>
                    ${products.map((p) => html`
                        <tr class="${raw(p.active ? '' : 'is-inactive')}">
                            <td data-label="Produto"><div class="cell-title">${p.name}</div><div class="cell-sub">${p.sku}</div></td>
                            <td data-label="Categoria">${p.categoryName}</td>
                            <td data-label="Saldo" class="num">
                                <span>${p.lowStock ? html`<span class="badge badge-warning">Baixo</span> ` : ''}${formatInt(p.quantity)}</span>
                            </td>
                            <td data-label="Mínimo" class="num">${formatInt(p.minStock)}</td>
                            <td data-label="Custo" class="num">${formatMoney(p.costPrice)}</td>
                            <td data-label="Venda" class="num">${formatMoney(p.salePrice)}</td>
                            <td data-label="Situação">${statusBadge(p.active)}</td>
                            <td class="actions">
                                ${p.active ? html`
                                    <button type="button" class="btn btn-success btn-sm" data-action="entry" data-id="${p.id}">Entrada</button>
                                    <button type="button" class="btn btn-danger-soft btn-sm" data-action="exit" data-id="${p.id}">Saída</button>` : ''}
                                <button type="button" class="btn btn-ghost btn-sm" data-action="edit" data-id="${p.id}">Editar</button>
                                <button type="button" class="btn btn-ghost btn-sm" data-action="toggle" data-id="${p.id}">${p.active ? 'Inativar' : 'Reativar'}</button>
                                <button type="button" class="btn btn-ghost btn-sm" data-action="delete" data-id="${p.id}"
                                    aria-label="Excluir ${p.name}">Excluir</button>
                            </td>
                        </tr>`)}
                </tbody>
            </table>
        </div>`;
}

function moneyValue(value) {
    return value === undefined || value === null ? '' : Number(value).toFixed(2);
}

function openProductDialog(categories, product, onSaved) {
    const isNew = !product;
    openFormDialog({
        title: isNew ? 'Novo produto' : 'Editar produto',
        submitLabel: isNew ? 'Cadastrar' : 'Salvar',
        body: html`
            <div class="form-grid">
                ${field('Nome', 'name', html`
                    <input id="f-name" name="name" required maxlength="150" autocomplete="off" value="${product?.name}">`,
                    { full: true })}
                ${field('SKU', 'sku', html`
                    <input id="f-sku" name="sku" required maxlength="50" autocomplete="off" value="${product?.sku}"
                        pattern="${SKU_PATTERN}"
                        data-pattern-message="Use apenas letras, números, ponto, hífen, barra ou sublinhado, sem espaços.">`,
                    { hint: 'Código único. É salvo em maiúsculas.' })}
                ${field('Categoria', 'categoryId', html`
                    <select id="f-categoryId" name="categoryId" required>
                        ${options(categories, { selected: product?.categoryId, placeholder: 'Selecione' })}
                    </select>`)}
                ${field('Descrição', 'description', html`
                    <textarea id="f-description" name="description" maxlength="500" rows="3">${product?.description}</textarea>`,
                    { full: true })}
                ${isNew
                    ? field('Quantidade inicial', 'initialQuantity', html`
                        <input id="f-initialQuantity" name="initialQuantity" type="number" min="0" max="999999999" step="1"
                            inputmode="numeric" value="0">`,
                        { hint: 'Registrada no histórico como entrada "Saldo inicial".' })
                    : field('Saldo atual', 'quantity', html`
                        <input id="f-quantity" value="${formatInt(product.quantity)}" disabled>`,
                        { hint: 'Alterado apenas por entradas e saídas.' })}
                ${field('Estoque mínimo', 'minStock', html`
                    <input id="f-minStock" name="minStock" type="number" required min="0" max="999999999" step="1"
                        inputmode="numeric" value="${product?.minStock ?? 0}">`,
                    { hint: 'Alerta quando o saldo ficar igual ou abaixo deste valor.' })}
                ${field('Preço de custo (R$)', 'costPrice', html`
                    <input id="f-costPrice" name="costPrice" type="number" required min="0" max="9999999999.99" step="0.01"
                        inputmode="decimal" value="${moneyValue(product?.costPrice)}">`)}
                ${field('Preço de venda (R$)', 'salePrice', html`
                    <input id="f-salePrice" name="salePrice" type="number" required min="0" max="9999999999.99" step="0.01"
                        inputmode="decimal" value="${moneyValue(product?.salePrice)}">`)}
            </div>`,

        onSubmit: async (form, close) => {
            const data = new FormData(form);
            const payload = {
                name: data.get('name').trim(),
                sku: data.get('sku').trim(),
                description: data.get('description').trim() || null,
                categoryId: Number(data.get('categoryId')),
                minStock: Number(data.get('minStock')),
                // Enviados como texto para o backend converter direto em BigDecimal, sem passar por float.
                costPrice: data.get('costPrice'),
                salePrice: data.get('salePrice'),
            };

            if (isNew) {
                payload.initialQuantity = Number(data.get('initialQuantity') || 0);
                if (payload.initialQuantity > 0) {
                    const confirmed = await confirmDialog({
                        title: 'Confirmar saldo inicial',
                        message: html`<p>O produto será cadastrado com <strong>${formatInt(payload.initialQuantity)}</strong>
                            unidade(s), registradas no histórico como entrada "Saldo inicial".</p>`,
                        confirmLabel: 'Cadastrar',
                    });
                    if (!confirmed) return;
                }
            }

            if (isNew) await api.post('/api/products', payload);
            else await api.put(`/api/products/${product.id}`, payload);
            close();
            toast(isNew ? 'Produto cadastrado.' : 'Produto atualizado.');
            onSaved();
        },
    });
}

async function toggleStatus(product, onChanged) {
    if (product.active) {
        const confirmed = await confirmDialog({
            title: 'Inativar produto',
            message: html`<p>Inativar <strong>${product.name}</strong>?</p>
                <p class="hint">Produtos inativos não aceitam movimentações e ficam fora do dashboard e dos alertas.
                O histórico é preservado e o produto pode ser reativado depois.</p>`,
            confirmLabel: 'Inativar',
            danger: true,
        });
        if (!confirmed) return;
    }
    try {
        await api.patch(`/api/products/${product.id}/status`, { active: !product.active });
        toast(product.active ? 'Produto inativado.' : 'Produto reativado.');
        onChanged();
    } catch (error) {
        toast(error.message, 'error');
    }
}

async function deleteProduct(product, onDeleted) {
    const confirmed = await confirmDialog({
        title: 'Excluir produto',
        message: html`<p>Excluir <strong>${product.name}</strong> (${product.sku})? Esta ação não pode ser desfeita.</p>
            <p class="hint">Produtos com movimentações não podem ser excluídos. Nesse caso, inative-os.</p>`,
        confirmLabel: 'Excluir',
        danger: true,
    });
    if (!confirmed) return;
    try {
        await api.delete(`/api/products/${product.id}`);
        toast('Produto excluído.');
        onDeleted();
    } catch (error) {
        toast(error.message, 'error');
    }
}

async function exportCsv(button, params) {
    button.disabled = true;
    try {
        await download('/api/reports/products.csv', params);
    } catch (error) {
        toast(error.message, 'error');
    } finally {
        button.disabled = false;
    }
}
