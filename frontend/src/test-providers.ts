import { provideAdminDomain } from './app/injection.admin';
import { provideDomain } from './app/injection';

/**
 * Providers added to every unit test (angular.json `test.options.providersFile`), like registering the
 * AIS locator in tests: repositories, use cases and the admin area resolve as in the app, and a spec only
 * mocks the `core/api` services (or a use case) it cares about.
 */
export default [provideDomain(), ...provideAdminDomain()];
