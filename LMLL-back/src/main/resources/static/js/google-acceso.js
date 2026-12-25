(async () => {
  const zona = document.getElementById('google-acceso');
  if (!zona) return;
  const error = document.getElementById('google-error');
  const vincular = zona.dataset.modo === 'vincular';
  const mostrarError = (mensaje) => { error.textContent = mensaje; error.hidden = false; };
  try {
    const respuesta = await fetch('/api/auth/google/config', { credentials: 'same-origin', cache: 'no-store' });
    if (!respuesta.ok) throw new Error('El acceso con Google no está disponible en este momento.');
    const configuracion = await respuesta.json();
    if (!configuracion.enabled) {
      if (vincular) mostrarError('El acceso con Google no está disponible en este momento.');
      return;
    }
    zona.hidden = false;
    await new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = 'https://accounts.google.com/gsi/client';
      script.async = true;
      const tiempo = setTimeout(() => reject(new Error('Google no respondió. Inténtalo de nuevo.')), 10000);
      script.onload = () => { clearTimeout(tiempo); resolve(); };
      script.onerror = () => { clearTimeout(tiempo); reject(new Error('No se pudo conectar con Google.')); };
      document.head.append(script);
    });
    google.accounts.id.initialize({
      client_id: configuracion.clientId,
      auto_select: false,
      callback: async ({ credential }) => {
        error.hidden = true;
        try {
          const csrf = await fetch('/api/auth/csrf', { credentials: 'same-origin', cache: 'no-store' });
          if (!csrf.ok) throw new Error('Actualiza la página e inténtalo de nuevo.');
          const cookie = document.cookie.split('; ').find(c => c.startsWith('XSRF-TOKEN='));
          if (!cookie) throw new Error('Habilita las cookies para continuar.');
          const res = await fetch(vincular ? '/api/auth/google/vincular' : '/api/auth/google', {
            method: 'POST', credentials: 'same-origin',
            headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(cookie.slice('XSRF-TOKEN='.length)) },
            body: JSON.stringify({ credential }),
          });
          if (!res.ok) {
            const datos = await res.json().catch(() => ({}));
            throw new Error(datos.mensaje || 'No se pudo completar el acceso con Google.');
          }
          if (vincular) { window.location.assign('/'); return; }
          const perfil = await res.json();
          window.location.assign(['ROLE_ADMIN', 'ROLE_ALMACENERO'].includes(perfil.rol) ? '/admin/dashboard' : '/');
        } catch (e) {
          mostrarError(e.message || 'No se pudo completar la operación.');
        }
      },
    });
    google.accounts.id.renderButton(document.getElementById('google-boton'), { theme: 'outline', size: 'large', text: 'continue_with' });
  } catch (e) {
    mostrarError(e.message || 'El acceso con Google no está disponible.');
  }
})();
