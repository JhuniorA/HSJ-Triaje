window.hospitalApi = {
    async request(path, options = {}) {
        const method = (options.method || 'GET').toUpperCase();
        const headers = new Headers(options.headers || {});

        if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) {
            const csrfResponse = await fetch(
                `${window.HOSPITAL_API_BASE}/api/auth/csrf`,
                { credentials: 'include', cache: 'no-store' }
            );
            if (!csrfResponse.ok) {
                throw new Error('No se pudo preparar la sesión de seguridad.');
            }
            const csrf = await csrfResponse.json();
            if (!csrf.token || !csrf.headerName) {
                throw new Error('El backend devolvió un token CSRF inválido.');
            }
            headers.set(csrf.headerName, csrf.token);
        }

        const response = await fetch(`${window.HOSPITAL_API_BASE}${path}`, {
            ...options,
            method,
            headers,
            credentials: 'include'
        });
        let payload = null;
        if (response.status !== 204) {
            const contentType = response.headers.get('content-type') || '';
            if (contentType.includes('application/json')) {
                payload = await response.json();
            } else {
                const text = await response.text();
                if (!response.ok) {
                    throw new Error(text || `Error HTTP ${response.status}`);
                }
                return text;
            }
        }
        if (!response.ok) {
            throw new Error(
                payload?.mensaje || payload?.message || payload?.detail ||
                `Error HTTP ${response.status}`
            );
        }
        return payload;
    }
};
