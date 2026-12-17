import {
  Dialog,
  DialogBody,
  DialogContent,
  DialogSurface,
  DialogTitle,
  Button as FluentButton,
  makeStyles,
  mergeClasses,
  tokens,
} from '@fluentui/react-components';
import { Dismiss20Regular } from '@fluentui/react-icons';
import type { ReactNode } from 'react';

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
    boxSizing: 'border-box',
    width: 'calc(100vw - 24px)',
    minWidth: 0,
    maxHeight: '92vh',
    overflowY: 'auto',
    borderRadius: tokens.borderRadiusMedium,
    borderTopWidth: tokens.strokeWidthThin,
    borderRightWidth: tokens.strokeWidthThin,
    borderBottomWidth: tokens.strokeWidthThin,
    borderLeftWidth: tokens.strokeWidthThin,
    borderTopStyle: 'solid',
    borderRightStyle: 'solid',
    borderBottomStyle: 'solid',
    borderLeftStyle: 'solid',
    borderTopColor: tokens.colorNeutralStroke2,
    borderRightColor: tokens.colorNeutralStroke2,
    borderBottomColor: tokens.colorNeutralStroke2,
    borderLeftColor: tokens.colorNeutralStroke2,
    boxShadow: tokens.shadow16,
    '@media (max-width: 639px)': {
      padding: tokens.spacingHorizontalL,
    },
  },
  surfaceMedium: {
    maxWidth: '42rem',
  },
  surfaceLarge: {
    maxWidth: '56rem',
  },
  body: {
    minWidth: 0,
  },
  title: {
    minWidth: 0,
  },
  headerDivider: {
    borderBottomWidth: tokens.strokeWidthThin,
    borderBottomStyle: 'solid',
    borderBottomColor: tokens.colorNeutralStroke2,
    paddingBottom: tokens.spacingVerticalM,
  },
  content: {
    minWidth: 0,
    overflowY: 'visible',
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

  return (
    <Dialog
      open
      modalType={closeDisabled ? 'alert' : 'modal'}
      onOpenChange={(_ev, data) => {
        if (!data.open && !closeDisabled) {
          onClose();
        }
      }}
    >
      <DialogSurface
        aria-labelledby={titleId}
        className={mergeClasses(
          styles.surface,
          maxWidthClass === 'max-w-4xl' ? styles.surfaceLarge : styles.surfaceMedium,
        )}
      >
        <DialogBody className={styles.body}>
          <DialogTitle
            id={titleId}
            className={mergeClasses(styles.title, !badges && !subtitle && styles.headerDivider)}
            action={
              <FluentButton
                appearance="subtle"
                size="small"
                aria-label="Close"
                icon={<Dismiss20Regular />}
                onClick={onClose}
                disabled={closeDisabled}
              />
            }
          >
            <span className="block min-w-0 break-words pr-2">{title}</span>
          </DialogTitle>
          <DialogContent className={styles.content}>
            {(badges || subtitle) && (
              <div className={`${styles.headerDivider} mb-3 min-w-0 space-y-1.5`}>
                {badges ? (
                  <div className="flex flex-wrap items-center gap-1.5">{badges}</div>
                ) : null}
                {subtitle}
              </div>
            )}
            {children}
          </DialogContent>
        </DialogBody>
      </DialogSurface>
    </Dialog>
  );
}
