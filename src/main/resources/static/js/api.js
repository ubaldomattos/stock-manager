// Cliente HTTP da API REST. Converte respostas de erro em ApiError com a mensagem do backend.

export class ApiError extends Error {
    constructor(status, message, fieldErrors = {}) {
        super(message);
        this.status = status;
        this.fieldErrors = fieldErrors;
    }
}

const NETWORK_ERROR = 'Não foi possível conectar ao servidor. Verifique se a aplicação está em execução.';

/** Monta a URL com parâmetros, ignorando valores vazios (undefined, null ou ''). */
export function withQuery(path, params = {}) {
    const query = new URLSearchParams();
    for (const [key, value] of Object.entries(params)) {
        if (value !== undefined && value !== null && value !== '') {
            query.append(key, value);
        }
    }
    const text = query.toString();
    return text ? `${path}?${text}` : path;
}

async function readJson(response) {
    const text = await response.text();
    if (!text) return null;
    try {
        return JSON.parse(text);
    } catch {
        return null;
    }
}

async function send(method, path, body) {
    const options = { method, headers: { Accept: 'application/json' } };
    if (body !== undefined) {
        options.headers['Content-Type'] = 'application/json';
        options.body = JSON.stringify(body);
    }

    let response;
    try {
        response = await fetch(path, options);
    } catch {
        throw new ApiError(0, NETWORK_ERROR);
    }

    if (response.status === 204) return null;
    const data = await readJson(response);
    if (!response.ok) {
        throw new ApiError(response.status, data?.message ?? `Erro ${response.status}.`, data?.fieldErrors ?? {});
    }
    return data;
}

export const api = {
    get: (path, params) => send('GET', withQuery(path, params)),
    post: (path, body) => send('POST', path, body),
    put: (path, body) => send('PUT', path, body),
    patch: (path, body) => send('PATCH', path, body),
    delete: (path) => send('DELETE', path),
};

/** Baixa um arquivo (ex.: CSV). Erros da API chegam como JSON e viram ApiError. */
export async function download(path, params) {
    let response;
    try {
        response = await fetch(withQuery(path, params));
    } catch {
        throw new ApiError(0, NETWORK_ERROR);
    }
    if (!response.ok) {
        const data = await readJson(response);
        throw new ApiError(response.status, data?.message ?? 'Não foi possível gerar o arquivo.');
    }

    const blob = await response.blob();
    const disposition = response.headers.get('Content-Disposition') ?? '';
    const filename = /filename="?([^";]+)"?/.exec(disposition)?.[1] ?? 'exportacao.csv';

    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    document.body.append(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
}
