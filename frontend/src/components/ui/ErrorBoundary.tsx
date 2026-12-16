import { Component, type ReactNode } from 'react';
import { Button } from './Button';

export interface ErrorBoundaryProps {
  children: ReactNode;
}

interface ErrorBoundaryState {
  hasError: boolean;
}

/**
 * Top-level React render error boundary preventing unrecoverable blank screens
 * while keeping internal error stack traces hidden from the UI.
 */
export class ErrorBoundary extends Component<ErrorBoundaryProps, ErrorBoundaryState> {
  override state: ErrorBoundaryState = { hasError: false };

  static getDerivedStateFromError(): ErrorBoundaryState {
    return { hasError: true };
  }

  override componentDidCatch(): void {
    // Deliberately avoid printing sensitive state or stack traces to user-facing DOM.
  }

  private handleReset = (): void => {
    this.setState({ hasError: false });
  };

  override render(): ReactNode {
    if (this.state.hasError) {
      return (
        <div className="flex min-h-screen items-center justify-center bg-slate-50 p-6">
          <section
            role="alert"
            className="w-full max-w-lg border border-slate-200 bg-white p-6 text-sm text-slate-800"
          >
            <h1 className="border-b border-slate-200 pb-3 text-base font-semibold text-slate-900">
              Unexpected Application Error
            </h1>
            <p className="mt-3 text-slate-600">
              The view encountered an unexpected rendering error. Reset the workspace or reload
              your browser tab to continue.
            </p>
            <div className="mt-5 flex flex-wrap gap-2 border-t border-slate-200 pt-4">
              <Button variant="primary" onClick={() => window.location.reload()}>
                Reload Application
              </Button>
              <Button variant="secondary" onClick={this.handleReset}>
                Retry View
              </Button>
            </div>
          </section>
        </div>
      );
    }

    return this.props.children;
  }
}
