import { FluentProvider, webLightTheme } from '@fluentui/react-components';
import { ErrorBoundary } from './components/ui/ErrorBoundary';
import { AuthProvider } from './features/auth/context/AuthProvider';
import { AppRoutes } from './routes/AppRoutes';
import { RouterProvider } from './routes/RouterContext';

export function App() {
  return (
    <ErrorBoundary>
      <FluentProvider theme={webLightTheme}>
        <RouterProvider>
          <AuthProvider>
            <AppRoutes />
          </AuthProvider>
        </RouterProvider>
      </FluentProvider>
    </ErrorBoundary>
  );
}

export default App;
