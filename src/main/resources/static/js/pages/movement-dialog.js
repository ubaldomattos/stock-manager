// Diálogo de entrada/saída, usado nas páginas de produtos e de movimentações.

import { api } from '../api.js';
import { html, openFormDialog, confirmDialog, field, options, setFieldError, toast, formatInt, todayIso } from '../ui.js';

/**
 * @param {'IN'|'OUT'} type
 * @param {{productId?: number, onDone?: Function}} config
 */
export async function openMovementDialog(type, { productId, onDone } = {}) {
    const isEntry = type === 'IN';
    let products;
    try {
        products = await api.get('/api/products', { active: true });
    } catch (error) {
        toast(error.message, 'error');
        return;
    }
    if (!products.length) {
        toast('Não há produtos ativos para movimentar.', 'warning');
        return;
    }
    const findProduct = (id) => products.find((p) => p.id === Number(id));
    const today = todayIso();

    openFormDialog({
        title: isEntry ? 'Registrar entrada' : 'Registrar saída',
        submitLabel: 'Continuar',
        body: html`
            <div class="form-grid">
                ${field('Produto', 'productId', html`
                    <select id="f-productId" name="productId" required>
                        ${options(products, {
                            selected: productId,
                            placeholder: 'Selecione',
                            label: (p) => `${p.name} (${p.sku}) · saldo ${formatInt(p.quantity)}`,
                        })}
                    </select>`, { full: true })}
                ${field('Quantidade', 'quantity', html`
                    <input id="f-quantity" name="quantity" type="number" required min="1" max="999999999" step="1" inputmode="numeric">`)}
                ${field('Data da movimentação', 'movementDate', html`
                    <input id="f-movementDate" name="movementDate" type="date" required max="${today}" value="${today}">`,
                    { hint: 'Pode ser retroativa. A data e hora do registro são gravadas à parte.' })}
                ${field(isEntry ? 'Observação' : 'Motivo ou observação', 'note', html`
                    <textarea id="f-note" name="note" maxlength="500" rows="2"
                        placeholder="${isEntry ? 'Ex.: compra NF 1234' : 'Ex.: venda, perda, uso interno'}"></textarea>`,
                    { full: true })}
            </div>`,

        onSubmit: async (form, close) => {
            const data = new FormData(form);
            const product = findProduct(data.get('productId'));
            const quantity = Number(data.get('quantity'));

            // Verificação antecipada só para orientar o usuário; a regra definitiva é aplicada no servidor.
            if (!isEntry && quantity > product.quantity) {
                setFieldError(form, 'quantity', `Saldo insuficiente: disponível ${formatInt(product.quantity)}.`);
                return;
            }

            const after = isEntry ? product.quantity + quantity : product.quantity - quantity;
            const confirmed = await confirmDialog({
                title: isEntry ? 'Confirmar entrada' : 'Confirmar saída',
                message: html`
                    <p>${isEntry ? 'Entrada' : 'Saída'} de <strong>${formatInt(quantity)}</strong> unidade(s) de
                        <strong>${product.name}</strong> (${product.sku}).</p>
                    <p>Saldo: ${formatInt(product.quantity)} → <strong>${formatInt(after)}</strong></p>`,
                confirmLabel: isEntry ? 'Registrar entrada' : 'Registrar saída',
                danger: !isEntry,
            });
            if (!confirmed) return;

            const movement = await api.post(isEntry ? '/api/movements/entries' : '/api/movements/exits', {
                productId: product.id,
                quantity,
                movementDate: data.get('movementDate'),
                note: data.get('note').trim() || null,
            });
            close();
            toast(`${isEntry ? 'Entrada' : 'Saída'} registrada. Novo saldo de ${product.name}: ${formatInt(movement.balanceAfter)}.`);
            if (movement.balanceAfter <= product.minStock) {
                toast(`Atenção: ${product.name} está com estoque baixo (mínimo ${formatInt(product.minStock)}).`, 'warning');
            }
            onDone?.(movement);
        },
    });
}
