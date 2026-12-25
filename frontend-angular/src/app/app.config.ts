import { ApplicationConfig, LOCALE_ID, provideBrowserGlobalErrorListeners } from '@angular/core';
import { registerLocaleData } from '@angular/common';
import localeEsPe from '@angular/common/locales/es-PE';
import { provideHttpClient, withInterceptors, withXsrfConfiguration } from '@angular/common/http';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { routes } from './app.routes';
import { errorInterceptor } from './interceptors/error.interceptor';
registerLocaleData(localeEsPe);
export const appConfig: ApplicationConfig = {
 providers: [
  provideBrowserGlobalErrorListeners(), { provide: LOCALE_ID, useValue: 'es-PE' },
  provideHttpClient(withXsrfConfiguration({ cookieName: 'XSRF-TOKEN', headerName: 'X-XSRF-TOKEN' }), withInterceptors([errorInterceptor])),
  provideRouter(routes, withComponentInputBinding()),
 ],
};
