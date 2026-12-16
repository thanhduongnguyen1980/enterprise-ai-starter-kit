import { useState } from 'react';
import {
  Badge as FluentBadge,
  Button as FluentButton,
  Dialog,
  DialogActions,
  DialogBody,
  DialogContent,
  DialogSurface,
  DialogTitle,
  DialogTrigger,
  Field,
  Input as FluentInput,
  makeStyles,
  Popover,
  PopoverSurface,
  PopoverTrigger,
  Select as FluentSelect,
  tokens,
  Tooltip,
} from '@fluentui/react-components';
import { Add20Regular, Info16Regular, ShieldCheckmark20Regular } from '@fluentui/react-icons';
import { Button } from '../../components/ui/Button';
import { Input } from '../../components/ui/Input';
import { PageHeader } from '../../components/ui/PageHeader';
import { StatusBadge } from '../../components/ui/StatusBadge';

const useStyles = makeStyles({
  controlRow: {
    display: 'flex',
    flexWrap: 'wrap',
    alignItems: 'center',
    gap: tokens.spacingHorizontalM,
  },
  compactField: {
    minWidth: '220px',
  },
  fluentSurfaceNote: {
    borderLeft: `2px solid ${tokens.colorBrandStroke1}`,
    paddingLeft: tokens.spacingHorizontalM,
  },
});

export function FluentPrimitivesView() {
  const styles = useStyles();
  const [dialogOpen, setDialogOpen] = useState(false);
  const [selectedPair, setSelectedPair] = useState('USD/VND');
  const [quoteInput, setQuoteInput] = useState('25415.00');

  return (
    <div className="space-y-8">
      <PageHeader
        title="Fluent 2 Controls & Existing TFX Primitives"
        subtitle="Tailwind v4 handles flat layout & 1px hairlines; @fluentui/react-components + Griffel makeStyles power interactive controls and floating overlays."
        actions={<StatusBadge tone="info">@fluentui/react-components v9</StatusBadge>}
      />

      {/* Section 1: Fluent 2 Interactive Controls */}
      <section aria-labelledby="fluent-controls-heading" className="space-y-4">
        <h2
          id="fluent-controls-heading"
          className="border-b border-slate-200 pb-2 text-base font-semibold text-slate-900"
        >
          1. Fluent 2 Controls (Griffel <code className="font-mono">makeStyles</code>)
        </h2>

        <div className={`${styles.controlRow} border-b border-slate-200 pb-5`}>
          <FluentButton appearance="primary" icon={<Add20Regular />}>
            Primary Action
          </FluentButton>
          <FluentButton appearance="secondary">Secondary</FluentButton>
          <FluentButton appearance="outline">Outline</FluentButton>
          <FluentButton appearance="subtle" icon={<ShieldCheckmark20Regular />}>
            Subtle
          </FluentButton>
          <FluentBadge appearance="tint" color="brand" shape="rounded">
            4-EYES REQUIRED
          </FluentBadge>
          <FluentBadge appearance="tint" color="success" shape="rounded">
            STP ELIGIBLE
          </FluentBadge>
          <FluentBadge appearance="tint" color="warning" shape="rounded">
            PENDING CHECKER
          </FluentBadge>
        </div>

        <div className="grid grid-cols-1 gap-x-8 gap-y-4 border-b border-slate-200 pb-6 md:grid-cols-2">
          <Field label="Currency Pair (Fluent Select)" className={styles.compactField}>
            <FluentSelect
              value={selectedPair}
              onChange={(_ev, data) => setSelectedPair(data.value)}
            >
              <option value="USD/VND">USD/VND</option>
              <option value="EUR/VND">EUR/VND</option>
              <option value="EUR/USD">EUR/USD</option>
              <option value="JPY/VND">JPY/VND</option>
            </FluentSelect>
          </Field>

          <Field
            label="Indicative Rate (Fluent Input)"
            hint="Stored as string; rendered tabular-nums"
            className={styles.compactField}
          >
            <FluentInput
              value={quoteInput}
              onChange={(_ev, data) => setQuoteInput(data.value)}
              contentAfter={
                <Tooltip content="Spot tolerance band is ±200 bps per OD-07." relationship="description">
                  <button
                    type="button"
                    aria-label="Spot tolerance details"
                    className="inline-flex items-center text-slate-600 hover:text-slate-900"
                  >
                    <Info16Regular />
                  </button>
                </Tooltip>
              }
            />
          </Field>
        </div>
      </section>

      {/* Section 2: Floating Overlays (Only allowed place for elevation/shadow) */}
      <section aria-labelledby="overlays-heading" className="space-y-4">
        <h2
          id="overlays-heading"
          className="border-b border-slate-200 pb-2 text-base font-semibold text-slate-900"
        >
          2. Floating Overlays (Dialog, Popover, Tooltip — Elevation Permitted)
        </h2>

        <div className={`${styles.fluentSurfaceNote} text-xs text-slate-600`}>
          Per <code className="font-mono">styling-fluent.md</code>, elevation shadows are
          restricted strictly to floating layers (<code className="font-mono">Dialog</code>,{' '}
          <code className="font-mono">Popover</code>, <code className="font-mono">Tooltip</code>,{' '}
          <code className="font-mono">Menu</code>, <code className="font-mono">Drawer</code>).
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <Dialog open={dialogOpen} onOpenChange={(_ev, data) => setDialogOpen(data.open)}>
            <DialogTrigger disableButtonEnhancement>
              <FluentButton appearance="primary">Open Fluent Dialog</FluentButton>
            </DialogTrigger>
            <DialogSurface>
              <DialogBody>
                <DialogTitle>Confirm 4-Eyes Approval</DialogTitle>
                <DialogContent>
                  <p className="text-sm text-slate-700">
                    Approve spot deal <code className="font-mono font-semibold">{selectedPair}</code>{' '}
                    at rate <span className="font-mono font-semibold tabular-nums">{quoteInput}</span>?
                  </p>
                </DialogContent>
                <DialogActions>
                  <DialogTrigger disableButtonEnhancement>
                    <FluentButton appearance="secondary">Cancel</FluentButton>
                  </DialogTrigger>
                  <FluentButton appearance="primary" onClick={() => setDialogOpen(false)}>
                    Approve Deal
                  </FluentButton>
                </DialogActions>
              </DialogBody>
            </DialogSurface>
          </Dialog>

          <Popover>
            <PopoverTrigger disableButtonEnhancement>
              <FluentButton appearance="secondary">Open Limit Popover</FluentButton>
            </PopoverTrigger>
            <PopoverSurface>
              <div className="space-y-1 text-xs text-slate-700">
                <div className="font-semibold text-slate-900">Pre-Trade Limit Hook (ADR-0004)</div>
                <div>
                  Adapter: <code className="font-mono">NoOpPreTradeLimitAdapter</code>
                </div>
                <div>
                  Status: <code className="font-mono">SKIPPED_MVP</code>
                </div>
              </div>
            </PopoverSurface>
          </Popover>

          <Tooltip content="T+2 value date calculated via BusinessDayCalculator" relationship="label">
            <FluentButton appearance="subtle">Hover for Fluent Tooltip</FluentButton>
          </Tooltip>
        </div>
      </section>

      {/* Section 3: Existing Production Primitives */}
      <section aria-labelledby="existing-ui-heading" className="space-y-4">
        <h2
          id="existing-ui-heading"
          className="border-b border-slate-200 pb-2 text-base font-semibold text-slate-900"
        >
          3. Existing TFX Primitives (<code className="font-mono">src/components/ui/</code>)
        </h2>

        <div className="grid grid-cols-1 gap-x-8 gap-y-4 md:grid-cols-2">
          <Input
            id="existing-tfx-input"
            label="Existing TFX Input (Tailwind v4)"
            value={quoteInput}
            onChange={(e) => setQuoteInput(e.target.value)}
            hint="Zero Fluent runtime dependency in production bundle."
          />
          <div className="flex flex-wrap items-end gap-2 pb-5">
            <Button variant="primary">TFX Primary</Button>
            <Button variant="secondary">TFX Secondary</Button>
            <Button variant="danger">TFX Danger</Button>
            <Button variant="ghost">TFX Ghost</Button>
          </div>
        </div>
      </section>
    </div>
  );
}
