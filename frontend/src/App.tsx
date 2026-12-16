import { ErrorBoundary } from './components/ui/ErrorBoundary';
import { AuthProvider } from './features/auth/context/AuthProvider';
import { AppRoutes } from './routes/AppRoutes';
import { RouterProvider } from './routes/RouterContext';

export function App() {
  return (
    <ErrorBoundary>
      <RouterProvider>
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </RouterProvider>
    </ErrorBoundary>
  );
}

export default App;
