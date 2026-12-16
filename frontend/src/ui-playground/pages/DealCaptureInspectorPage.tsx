import { useState, type FormEvent } from 'react';
import {
  DrawerBody,
  DrawerHeader,
  DrawerHeaderTitle,
  Button as FluentButton,
  OverlayDrawer,
} from '@fluentui/react-components';
import { Dismiss20Regular, Eye20Regular } from '@fluentui/react-icons';
import { Button } from '../../components/ui/Button';
import { Input } from '../../components/ui/Input';
import { PageHeader } from '../../components/ui/PageHeader';
import { StatusBadge } from '../../components/ui/StatusBadge';
import { formatMoneyString } from '../../lib/formatMoney';

export function DealCaptureInspectorPage() {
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
        subtitle="2-column flat form directly on bg-white canvas paired with a Fluent OverlayDrawer for 4-Eyes & Pre-Trade Limit verification."
        actions={
          <FluentButton
            appearance="secondary"
            icon={<Eye20Regular />}
            onClick={() => setDrawerOpen(true)}
          >
            Open Compliance Inspector
          </FluentButton>
        }
      />

      <form onSubmit={handleSubmit} className="space-y-6">
        <section>
          <h2 className="mb-4 border-b border-slate-200 pb-2 text-base font-semibold text-slate-900">
            Trade Economics (String-Safe Inputs)
          </h2>

          <div className="grid grid-cols-1 gap-x-8 gap-y-4 md:grid-cols-2">
            <div className="space-y-1.5">
              <label htmlFor="capture-pair" className="block text-sm font-medium text-slate-700">
                Currency Pair
              </label>
              <select
                id="capture-pair"
                value={pair}
                onChange={(e) => {
                  const val = e.target.value;
                  if (val === 'USD/VND' || val === 'EUR/VND' || val === 'EUR/USD') {
                    setPair(val);
                  }
                }}
                className="block h-8 w-full rounded border border-slate-300 bg-white px-2.5 text-sm text-slate-900 focus:border-blue-700 focus:outline-none focus:ring-1 focus:ring-blue-700"
              >
                <option value="USD/VND">USD/VND</option>
                <option value="EUR/VND">EUR/VND</option>
                <option value="EUR/USD">EUR/USD</option>
              </select>
            </div>

            <div className="space-y-1.5">
              <label htmlFor="capture-side" className="block text-sm font-medium text-slate-700">
                Side
              </label>
              <select
                id="capture-side"
                value={side}
                onChange={(e) => setSide(e.target.value === 'SELL' ? 'SELL' : 'BUY')}
                className="block h-8 w-full rounded border border-slate-300 bg-white px-2.5 text-sm text-slate-900 focus:border-blue-700 focus:outline-none focus:ring-1 focus:ring-blue-700"
              >
                <option value="BUY">BUY</option>
                <option value="SELL">SELL</option>
              </select>
            </div>

            <Input
              id="capture-base-amount"
              label="Base Notional"
              value={baseAmount}
              onChange={(e) => setBaseAmount(e.target.value)}
              className="text-right font-mono tabular-nums"
              hint="Decimal string transmitted directly to backend BigDecimal."
            />

            <Input
              id="capture-spot-rate"
              label="Agreed Spot Rate"
              value={spotRate}
              onChange={(e) => setSpotRate(e.target.value)}
              className="text-right font-mono tabular-nums"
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

        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-200 pt-4">
          <div className="text-xs text-slate-600">
            Idempotency-Key header is auto-generated per submission (<code className="font-mono">ADR-0005</code>).
          </div>
          <div className="flex items-center gap-2">
            <Button variant="secondary" onClick={() => setDrawerOpen(true)}>
              Preview Routing
            </Button>
            <Button type="submit" variant="primary">
              Submit &amp; Inspect
            </Button>
          </div>
        </div>
      </form>

      {submittedNote ? (
        <div
          role="status"
          className="border-l-2 border-blue-700 bg-slate-50 px-4 py-2.5 text-xs text-slate-800"
        >
          {submittedNote}
        </div>
      ) : null}

      <OverlayDrawer
        position="end"
        open={drawerOpen}
        onOpenChange={(_ev, data) => setDrawerOpen(data.open)}
        size="medium"
      >
        <DrawerHeader className="border-b border-slate-200">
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

        <DrawerBody className="divide-y divide-slate-200">
          <div className="space-y-2 py-4">
            <div className="text-xs font-semibold uppercase tracking-wider text-slate-600">
              Trade Summary
            </div>
            <div className="flex items-center justify-between text-sm">
              <span className="text-slate-600">Pair / Side</span>
              <span className="font-semibold text-slate-900">
                {pair} ({side})
              </span>
            </div>
            <div className="flex items-center justify-between text-sm">
              <span className="text-slate-600">Notional</span>
              <span className="font-mono font-semibold tabular-nums text-slate-900">
                {formatMoneyString(baseAmount, pair.slice(0, 3))}
              </span>
            </div>
            <div className="flex items-center justify-between text-sm">
              <span className="text-slate-600">Spot Rate</span>
              <span className="font-mono font-semibold tabular-nums text-slate-900">
                {spotRate}
              </span>
            </div>
          </div>

          <div className="space-y-2 py-4">
            <div className="text-xs font-semibold uppercase tracking-wider text-slate-600">
              Workflow Policy (ADR-0003)
            </div>
            <div className="flex items-center justify-between">
              <span className="text-sm text-slate-700">Book {bookCode}</span>
              <StatusBadge tone="warning">4-Eyes Required</StatusBadge>
            </div>
            <p className="text-xs text-slate-600">
              Notional exceeds book STP threshold (50,000.00 USD). Checker approval from a different
              user in Desk <code className="font-mono">FX_HCM</code> is mandatory.
            </p>
          </div>

          <div className="space-y-2 py-4">
            <div className="text-xs font-semibold uppercase tracking-wider text-slate-600">
              Pre-Trade Limit Hook (ADR-0004)
            </div>
            <div className="flex items-center justify-between">
              <span className="text-sm text-slate-700">Counterparty {counterparty}</span>
              <StatusBadge tone="neutral">SKIPPED_MVP</StatusBadge>
            </div>
            <p className="text-xs text-slate-600">
              Wave 2B hook ready via <code className="font-mono">PreTradeLimitPort</code>.
            </p>
          </div>
        </DrawerBody>
      </OverlayDrawer>
    </div>
  );
}
