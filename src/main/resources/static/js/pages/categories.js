import { api } from '../api.js';
import {
    html, mount, pageHeader, emptyState, field, toast, openFormDialog, confirmDialog, formatDateTime,
} from '../ui.js';

export async function renderCategories(container) {
    let categories = await api.get('/api/categories');

    mount(container, html`
        ${pageHeader('Categorias', 'Agrupamento dos produtos', html`
            <button type="button" class="btn btn-primary" data-action="new">Nova categoria</button>`)}
        <section class="card"><div data-table></div></section>`);

    const tableBox = container.querySelector('[data-table]');

    const refresh = async () => {
        try {
            categories = await api.get('/api/categories');
            renderTable();
        } catch (error) {
            toast(error.message, 'error');
        }
    };

    const renderTable = () => {
        mount(tableBox, categories.length ? html`
            <div class="table-wrap">
                <table class="table responsive">
                    <thead><tr><th>Nome</th><th>Criada em</th><th class="actions"><span class="sr-only">Ações</span></th></tr></thead>
                    <tbody>
                        ${categories.map((c) => html`
                            <tr>
                                <td data-label="Nome" class="cell-title">${c.name}</td>
                                <td data-label="Criada em">${formatDateTime(c.createdAt)}</td>
                                <td class="actions">
                                    <button type="button" class="btn btn-ghost btn-sm" data-action="edit" data-id="${c.id}">Editar</button>
                                    <button type="button" class="btn btn-danger-soft btn-sm" data-action="delete" data-id="${c.id}">Excluir</button>
                                </td>
                            </tr>`)}
                    </tbody>
                </table>
            </div>` : emptyState('Nenhuma categoria cadastrada. Crie a primeira para começar a cadastrar produtos.'));
    };

    container.addEventListener('click', async (event) => {
        const button = event.target.closest('[data-action]');
        if (!button) return;
        const category = categories.find((c) => c.id === Number(button.dataset.id));

        switch (button.dataset.action) {
            case 'new':
                openCategoryDialog(null, refresh);
                break;
            case 'edit':
                openCategoryDialog(category, refresh);
                break;
            case 'delete':
                await deleteCategory(category, refresh);
                break;
            default:
        }
    });

    renderTable();
}

function openCategoryDialog(category, onSaved) {
    const isNew = !category;
    openFormDialog({
        title: isNew ? 'Nova categoria' : 'Editar categoria',
        submitLabel: isNew ? 'Cadastrar' : 'Salvar',
        body: field('Nome', 'name', html`
            <input id="f-name" name="name" required maxlength="100" autocomplete="off" value="${category?.name}">`,
            { hint: 'Não pode repetir o nome de outra categoria.' }),
        onSubmit: async (form, close) => {
            const payload = { name: new FormData(form).get('name').trim() };
            if (isNew) await api.post('/api/categories', payload);
            else await api.put(`/api/categories/${category.id}`, payload);
            close();
            toast(isNew ? 'Categoria cadastrada.' : 'Categoria atualizada.');
            onSaved();
        },
    });
}

async function deleteCategory(category, onDeleted) {
    const confirmed = await confirmDialog({
        title: 'Excluir categoria',
        message: html`<p>Excluir a categoria <strong>${category.name}</strong>? Esta ação não pode ser desfeita.</p>
            <p class="hint">Categorias com produtos associados não podem ser excluídas.</p>`,
        confirmLabel: 'Excluir',
        danger: true,
    });
    if (!confirmed) return;
    try {
        await api.delete(`/api/categories/${category.id}`);
        toast('Categoria excluída.');
        onDeleted();
    } catch (error) {
        toast(error.message, 'error');
    }
}
