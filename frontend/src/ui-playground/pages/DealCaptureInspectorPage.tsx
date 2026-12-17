import {
  DrawerBody,
  DrawerHeader,
  DrawerHeaderTitle,
  Button as FluentButton,
  Select as FluentSelect,
  OverlayDrawer,
  makeStyles,
} from '@fluentui/react-components';
import { Dismiss20Regular, Eye20Regular } from '@fluentui/react-icons';
import { useState, type FormEvent } from 'react';
import { Button } from '../../components/ui/Button';
import { Input } from '../../components/ui/Input';
import { PageHeader } from '../../components/ui/PageHeader';
import { StatusBadge } from '../../components/ui/StatusBadge';
import { StatusBanner } from '../../components/ui/StatusBanner';
import { formatMoneyString } from '../../lib/formatMoney';

const useStyles = makeStyles({
  fullWidth: {
    width: '100%',
  },
});

export function DealCaptureInspectorPage() {
  const styles = useStyles();
  const [pair, setPair] = useState<'USD/VND' | 'EUR/VND' | 'EUR/USD'>('USD/VND');
  const [side, setSide] = useState<'BUY' | 'SELL'>('BUY');
  const [baseAmount, setBaseAmount] = useState('250000.00');
  const [spotRate, setSpotRate] = useState('25415.00');
  const [counterparty, setCounterparty] = useState('CPTY-VCB-01');
  const [bookCode, setBookCode] = useState('HCM-SPOT-01');
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [submittedNote, setSubmittedNote] = useState<string | null>(null);

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmittedNote(
      `Captured ${side} ${formatMoneyString(baseAmount, pair.slice(0, 3))} @ ${spotRate} on ${bookCode}.`,
    );
    setDrawerOpen(true);
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title="FX Spot Deal Capture + Inspector Drawer"
        subtitle="2-column flat form on surface canvas paired with Fluent Select and OverlayDrawer for 4-Eyes verification."
        actions={
          <FluentButton
            appearance="secondary"
            size="small"
            icon={<Eye20Regular />}
            onClick={() => setDrawerOpen(true)}
          >
            Open Compliance Inspector
          </FluentButton>
        }
      />

      <form onSubmit={handleSubmit} className="space-y-6">
        <section>
          <h2 className="mb-4 border-b border-stroke pb-2 text-base font-semibold text-ink">
            Trade Economics (String-Safe Inputs)
          </h2>

          <div className="grid grid-cols-1 gap-x-8 gap-y-4 md:grid-cols-2">
            <div className="space-y-1.5">
              <label htmlFor="capture-pair" className="block text-sm font-medium text-ink">
                Currency Pair
              </label>
              <FluentSelect
                id="capture-pair"
                value={pair}
                className={styles.fullWidth}
                onChange={(_ev, data) => {
                  if (
                    data.value === 'USD/VND' ||
                    data.value === 'EUR/VND' ||
                    data.value === 'EUR/USD'
                  ) {
                    setPair(data.value);
                  }
                }}
              >
                <option value="USD/VND">USD/VND</option>
                <option value="EUR/VND">EUR/VND</option>
                <option value="EUR/USD">EUR/USD</option>
              </FluentSelect>
            </div>

            <div className="space-y-1.5">
              <label htmlFor="capture-side" className="block text-sm font-medium text-ink">
                Side
              </label>
              <FluentSelect
                id="capture-side"
                value={side}
                className={styles.fullWidth}
                onChange={(_ev, data) => setSide(data.value === 'SELL' ? 'SELL' : 'BUY')}
              >
                <option value="BUY">BUY</option>
                <option value="SELL">SELL</option>
              </FluentSelect>
            </div>

            <Input
              id="capture-base-amount"
              label="Base Notional"
              value={baseAmount}
              onChange={(e) => setBaseAmount(e.target.value)}
              className="[&_input]:text-right [&_input]:font-mono [&_input]:tabular-nums"
              hint="Decimal string transmitted directly to backend BigDecimal."
            />

            <Input
              id="capture-spot-rate"
              label="Agreed Spot Rate"
              value={spotRate}
              onChange={(e) => setSpotRate(e.target.value)}
              className="[&_input]:text-right [&_input]:font-mono [&_input]:tabular-nums"
              hint="Validated against ±200 bps tolerance band on server."
            />

            <Input
              id="capture-counterparty"
              label="Counterparty Code"
              value={counterparty}
              onChange={(e) => setCounterparty(e.target.value)}
            />

            <Input
              id="capture-book"
              label="Trading Book (Desk: FX_HCM)"
              value={bookCode}
              onChange={(e) => setBookCode(e.target.value)}
            />
          </div>
        </section>

        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-stroke pt-4">
          <div className="text-xs text-ink-muted">
            Idempotency-Key header is auto-generated per submission (<code className="font-mono">ADR-0005</code>).
          </div>
          <div className="flex items-center gap-2">
            <Button variant="secondary" size="small" onClick={() => setDrawerOpen(true)}>
              Preview Routing
            </Button>
            <Button type="submit" variant="primary" size="small">
              Submit &amp; Inspect
            </Button>
          </div>
        </div>
      </form>

      {submittedNote ? <StatusBanner tone="info">{submittedNote}</StatusBanner> : null}

      <OverlayDrawer
        position="end"
        open={drawerOpen}
        onOpenChange={(_ev, data) => setDrawerOpen(data.open)}
        size="medium"
      >
        <DrawerHeader className="border-b border-stroke">
          <DrawerHeaderTitle
            action={
              <FluentButton
                appearance="subtle"
                aria-label="Close inspector"
                icon={<Dismiss20Regular />}
                onClick={() => setDrawerOpen(false)}
              />
            }
          >
            4-Eyes &amp; Limit Routing Inspector
          </DrawerHeaderTitle>
        </DrawerHeader>

        <DrawerBody className="divide-y divide-stroke">
          <div className="space-y-2 py-4">
            <div className="text-xs font-semibold text-ink-muted">Trade Summary</div>
            <div className="flex items-center justify-between text-sm">
              <span className="text-ink-muted">Pair / Side</span>
              <span className="font-semibold text-ink">
                {pair} ({side})
              </span>
            </div>
            <div className="flex items-center justify-between text-sm">
              <span className="text-ink-muted">Notional</span>
              <span className="font-mono font-semibold tabular-nums text-ink">
                {formatMoneyString(baseAmount, pair.slice(0, 3))}
              </span>
            </div>
            <div className="flex items-center justify-between text-sm">
              <span className="text-ink-muted">Spot Rate</span>
              <span className="font-mono font-semibold tabular-nums text-ink">{spotRate}</span>
            </div>
          </div>

          <div className="space-y-2 py-4">
            <div className="text-xs font-semibold text-ink-muted">Workflow Policy (ADR-0003)</div>
            <div className="flex items-center justify-between">
              <span className="text-sm text-ink-secondary">Book {bookCode}</span>
              <StatusBadge tone="warning">4-Eyes Required</StatusBadge>
            </div>
            <p className="text-xs text-ink-muted">
              Notional exceeds book STP threshold (50,000.00 USD). Checker approval from a different
              user in Desk <code className="font-mono">FX_HCM</code> is mandatory.
            </p>
          </div>

          <div className="space-y-2 py-4">
            <div className="text-xs font-semibold text-ink-muted">
              Pre-Trade Limit Hook (ADR-0004)
            </div>
            <div className="flex items-center justify-between">
              <span className="text-sm text-ink-secondary">Counterparty {counterparty}</span>
              <StatusBadge tone="neutral">SKIPPED_MVP</StatusBadge>
            </div>
            <p className="text-xs text-ink-muted">
              Wave 2B hook ready via <code className="font-mono">PreTradeLimitPort</code>.
            </p>
          </div>
        </DrawerBody>
      </OverlayDrawer>
    </div>
  );
}
