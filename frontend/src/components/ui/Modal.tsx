import { makeStyles, tokens } from '@fluentui/react-components';
import { Dismiss20Regular } from '@fluentui/react-icons';
import { useEffect, type ReactNode } from 'react';
import { Button } from './Button';

export interface ModalProps {
  titleId: string;
  title: ReactNode;
  subtitle?: ReactNode;
  badges?: ReactNode;
  maxWidthClass?: 'max-w-2xl' | 'max-w-4xl';
  closeDisabled?: boolean;
  onClose: () => void;
  children: ReactNode;
}

const useStyles = makeStyles({
  surface: {
    backgroundColor: tokens.colorNeutralBackground1,
    borderTopColor: tokens.colorNeutralStroke1,
    borderRightColor: tokens.colorNeutralStroke1,
    borderBottomColor: tokens.colorNeutralStroke1,
    borderLeftColor: tokens.colorNeutralStroke1,
    borderRadius: tokens.borderRadiusMedium,
    boxShadow: tokens.shadow28,
  },
});

export function Modal({
  titleId,
  title,
  subtitle,
  badges,
  maxWidthClass = 'max-w-2xl',
  closeDisabled = false,
  onClose,
  children,
}: ModalProps) {
  const styles = useStyles();

  useEffect(() => {
    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape' && !closeDisabled) {
        onClose();
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [closeDisabled, onClose]);

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby={titleId}
    >
      <div
        className={`${styles.surface} max-h-[92vh] w-full ${maxWidthClass} overflow-y-auto border p-6`}
      >
        <div className="flex flex-wrap items-start justify-between gap-4 border-b border-slate-200 pb-4">
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <h2 id={titleId} className="text-lg font-semibold text-slate-900">
                {title}
              </h2>
              {badges}
            </div>
            {subtitle}
          </div>
          <Button
            variant="secondary"
            icon={<Dismiss20Regular />}
            onClick={onClose}
            disabled={closeDisabled}
          >
            Close
          </Button>
        </div>
        {children}
      </div>
    </div>
  );
}
