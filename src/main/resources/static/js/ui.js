// Utilitários de interface: templates seguros, formatação, avisos, diálogos e formulários.

// ---------- templates HTML ----------
//
// Toda interpolação em html`...` é escapada, o que impede injeção de HTML/script com dados do usuário.
// O resultado é um "Raw" (HTML confiável) e pode ser aninhado em outros templates sem escape duplo.

class Raw {
    constructor(value) {
        this.value = value;
    }
}

/** Marca um trecho como HTML confiável. Use apenas com texto fixo do código, nunca com dados. */
export const raw = (value) => new Raw(value);

const ESCAPES = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };

export function escapeHtml(value) {
    return String(value).replace(/[&<>"']/g, (char) => ESCAPES[char]);
}

function render(value) {
    if (value === null || value === undefined || value === false) return '';
    if (value instanceof Raw) return value.value;
    if (Array.isArray(value)) return value.map(render).join('');
    return escapeHtml(value);
}

export function html(strings, ...values) {
    let out = strings[0];
    values.forEach((value, i) => {
        out += render(value) + strings[i + 1];
    });
    return new Raw(out);
}

export function mount(element, content) {
    element.innerHTML = render(content);
}

// ---------- formatação ----------

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const integer = new Intl.NumberFormat('pt-BR');

// Valores monetários chegam como número JSON. A conversão é só para exibição: os cálculos
// ficam no backend, com BigDecimal.
export const formatMoney = (value) => currency.format(Number(value ?? 0));
export const formatInt = (value) => integer.format(value ?? 0);

/** "2024-01-15" → "15/01/2024", sem passar por Date (evita deslocamento de fuso). */
export function formatDate(iso) {
    if (!iso) return '';
    const [year, month, day] = iso.slice(0, 10).split('-');
    return `${day}/${month}/${year}`;
}

export function formatDateTime(iso) {
    if (!iso) return '';
    return new Date(iso).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' });
}

/** Data de hoje no fuso local, no formato aceito por <input type="date">. */
export function todayIso() {
    const now = new Date();
    return new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

export function firstDayOfMonthIso() {
    return `${todayIso().slice(0, 8)}01`;
}

export function debounce(fn, delay = 250) {
    let timer;
    return (...args) => {
        clearTimeout(timer);
        timer = setTimeout(() => fn(...args), delay);
    };
}

// ---------- componentes ----------

export function pageHeader(title, subtitle, actions = '') {
    return html`
        <header class="page-header">
            <div>
                <h1>${title}</h1>
                ${subtitle ? html`<p class="muted">${subtitle}</p>` : ''}
            </div>
            <div class="page-actions">${actions}</div>
        </header>`;
}

export const loadingState = () => html`<div class="loading">Carregando…</div>`;
export const emptyState = (message) => html`<div class="empty">${message}</div>`;

export function typeBadge(type) {
    return type === 'IN'
        ? html`<span class="badge badge-in">Entrada</span>`
        : html`<span class="badge badge-out">Saída</span>`;
}

export function statusBadge(active) {
    return active
        ? html`<span class="badge badge-active">Ativo</span>`
        : html`<span class="badge badge-muted">Inativo</span>`;
}

/** Opções de <select>. O item cujo valor coincide com "selected" vem marcado. */
export function options(items, { value = (i) => i.id, label = (i) => i.name, selected, placeholder } = {}) {
    const current = selected === undefined || selected === null ? '' : String(selected);
    return html`
        ${placeholder !== undefined ? html`<option value="">${placeholder}</option>` : ''}
        ${items.map((item) => {
            const itemValue = String(value(item));
            return html`<option value="${itemValue}" ${raw(itemValue === current ? 'selected' : '')}>${label(item)}</option>`;
        })}`;
}

/** Campo de formulário com rótulo, dica e espaço para mensagem de erro. O controle deve ter id="f-{name}". */
export function field(label, name, control, { hint, full = false } = {}) {
    return html`
        <div class="field ${raw(full ? 'field-full' : '')}">
            <label for="f-${name}">${label}</label>
            ${control}
            ${hint ? html`<small class="hint">${hint}</small>` : ''}
            <small class="field-error" data-error-for="${name}"></small>
        </div>`;
}

// ---------- avisos ----------

export function toast(message, type = 'success') {
    const container = document.getElementById('toasts');
    const element = document.createElement('div');
    element.className = `toast toast-${type}`;
    element.setAttribute('role', type === 'error' ? 'alert' : 'status');
    element.textContent = message;
    element.addEventListener('click', () => element.remove());
    container.append(element);
    setTimeout(() => element.classList.add('leaving'), 4500);
    setTimeout(() => element.remove(), 5000);
}

// ---------- validação de formulários ----------

function validationMessage(element) {
    const v = element.validity;
    if (v.valueMissing) return 'Campo obrigatório.';
    if (v.badInput) return 'Valor inválido.';
    if (v.patternMismatch) return element.dataset.patternMessage ?? 'Formato inválido.';
    if (v.tooLong) return `Use no máximo ${element.maxLength} caracteres.`;
    if (v.rangeUnderflow) return `O valor mínimo é ${element.min}.`;
    if (v.rangeOverflow) {
        return element.type === 'date' ? 'A data não pode ser futura.' : `O valor máximo é ${element.max}.`;
    }
    if (v.stepMismatch) return element.step === '1' ? 'Informe um número inteiro.' : 'Use no máximo 2 casas decimais.';
    return element.validationMessage || 'Valor inválido.';
}

export function setFieldError(form, name, message) {
    const slot = form.querySelector(`[data-error-for="${CSS.escape(name)}"]`);
    const input = form.elements.namedItem(name);
    if (input instanceof Element) input.setAttribute('aria-invalid', 'true');
    if (!slot) return false;
    slot.textContent = message;
    return true;
}

function clearFieldError(form, name) {
    const slot = form.querySelector(`[data-error-for="${CSS.escape(name)}"]`);
    if (slot) slot.textContent = '';
    const input = form.elements.namedItem(name);
    if (input instanceof Element) input.removeAttribute('aria-invalid');
}

function clearErrors(form) {
    form.querySelectorAll('[data-error-for]').forEach((slot) => { slot.textContent = ''; });
    form.querySelectorAll('[aria-invalid]').forEach((input) => input.removeAttribute('aria-invalid'));
    const general = form.querySelector('.form-error');
    if (general) general.hidden = true;
}

/** Valida no navegador antes de enviar. A API valida de novo; isto só dá retorno imediato. */
function validateForm(form) {
    let firstInvalid = null;
    for (const element of form.elements) {
        if (!element.name || !element.willValidate) continue;
        let message = element.validity.valid ? null : validationMessage(element);
        if (!message && element.required && typeof element.value === 'string' && !element.value.trim()) {
            message = 'Campo obrigatório.';
        }
        if (message) {
            setFieldError(form, element.name, message);
            firstInvalid ??= element;
        }
    }
    firstInvalid?.focus();
    return !firstInvalid;
}

/** Mostra os erros devolvidos pela API: por campo, quando houver, e a mensagem geral. */
function showApiError(form, error) {
    Object.entries(error.fieldErrors ?? {}).forEach(([name, message]) => setFieldError(form, name, message));
    const general = form.querySelector('.form-error');
    general.textContent = error.message ?? 'Erro inesperado. Tente novamente.';
    general.hidden = false;
}

// ---------- diálogos ----------

/**
 * Abre um formulário em diálogo modal. onSubmit(form, close) é chamado após a validação local.
 * Se lançar erro, a mensagem aparece no próprio formulário e ele continua aberto.
 */
export function openFormDialog({ title, body, submitLabel = 'Salvar', onSubmit, onOpen }) {
    const dialog = document.createElement('dialog');
    dialog.className = 'modal';
    mount(dialog, html`
        <form class="modal-content" novalidate>
            <header class="modal-header">
                <h2>${title}</h2>
                <button type="button" class="icon-btn" data-close aria-label="Fechar">
                    <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M18 6 6 18M6 6l12 12"/></svg>
                </button>
            </header>
            <div class="modal-body">
                ${body}
                <p class="form-error" role="alert" hidden></p>
            </div>
            <footer class="modal-footer">
                <button type="button" class="btn btn-ghost" data-close>Cancelar</button>
                <button type="submit" class="btn btn-primary">${submitLabel}</button>
            </footer>
        </form>`);
    document.body.append(dialog);

    const form = dialog.querySelector('form');
    const submitButton = form.querySelector('[type="submit"]');
    const close = () => dialog.close();

    dialog.addEventListener('close', () => dialog.remove());
    dialog.querySelectorAll('[data-close]').forEach((button) => button.addEventListener('click', close));
    form.addEventListener('input', (event) => {
        if (event.target.name) clearFieldError(form, event.target.name);
    });
    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        clearErrors(form);
        if (!validateForm(form)) return;
        submitButton.disabled = true;
        try {
            await onSubmit(form, close);
        } catch (error) {
            showApiError(form, error);
        } finally {
            submitButton.disabled = false;
        }
    });

    dialog.showModal();
    onOpen?.(form);
    form.querySelector('input:not([disabled]), select, textarea')?.focus();
    return { dialog, form, close };
}

/**
 * Pede confirmação. Resolve com { note } se confirmado, ou null se cancelado (inclusive pela tecla Esc).
 * Com noteLabel, exibe um campo de observação opcional.
 */
export function confirmDialog({ title, message, confirmLabel = 'Confirmar', danger = false, noteLabel }) {
    return new Promise((resolve) => {
        const dialog = document.createElement('dialog');
        dialog.className = 'modal modal-sm';
        mount(dialog, html`
            <form class="modal-content">
                <header class="modal-header"><h2>${title}</h2></header>
                <div class="modal-body">
                    ${message}
                    ${noteLabel ? html`
                        <div class="field">
                            <label for="confirm-note">${noteLabel}</label>
                            <textarea id="confirm-note" name="note" maxlength="500" rows="2"></textarea>
                        </div>` : ''}
                </div>
                <footer class="modal-footer">
                    <button type="button" class="btn btn-ghost" data-cancel>Cancelar</button>
                    <button type="submit" class="btn ${raw(danger ? 'btn-danger' : 'btn-primary')}">${confirmLabel}</button>
                </footer>
            </form>`);
        document.body.append(dialog);

        let result = null;
        dialog.querySelector('form').addEventListener('submit', (event) => {
            event.preventDefault();
            result = { note: dialog.querySelector('[name="note"]')?.value.trim() ?? '' };
            dialog.close();
        });
        dialog.querySelector('[data-cancel]').addEventListener('click', () => dialog.close());
        dialog.addEventListener('close', () => {
            dialog.remove();
            resolve(result);
        });

        dialog.showModal();
        // Foco inicial em "Cancelar" (ou na observação), para que Enter não confirme por engano.
        dialog.querySelector(noteLabel ? 'textarea' : '[data-cancel]').focus();
    });
}
