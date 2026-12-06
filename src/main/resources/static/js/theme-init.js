// Carregado de forma síncrona no <head>: define o tema antes da primeira pintura.
(function () {
    try {
        var theme = localStorage.getItem('theme');
        if (theme !== 'light' && theme !== 'dark') {
            theme = window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
        }
        document.documentElement.dataset.theme = theme;
    } catch (e) {
        document.documentElement.dataset.theme = 'light';
    }
})();
