import { useState } from 'react';
import { Button } from '../../components/ui/Button';
import { PageHeader } from '../../components/ui/PageHeader';
import { StatusBadge } from '../../components/ui/StatusBadge';
import { formatMoneyString } from '../../lib/formatMoney';

interface BookSample {
  code: string;
  desk: string;
  stpEnabled: boolean;
  maxStpUsd: string;
  updatedBy: string;
}

const BOOK_SAMPLES: readonly BookSample[] = [
  { code: 'HCM-SPOT-01', desk: 'FX_HCM', stpEnabled: true, maxStpUsd: '50000.00', updatedBy: 'supervisor_hcm01' },
  { code: 'HCM-CORP-02', desk: 'FX_HCM', stpEnabled: false, maxStpUsd: '0.00', updatedBy: 'supervisor_hcm01' },
  { code: 'HN-SPOT-01', desk: 'FX_HN', stpEnabled: true, maxStpUsd: '25000.00', updatedBy: 'supervisor_hn01' },
];

export function SplitPaneMasterDetailView() {
  const [selectedCode, setSelectedCode] = useState<string>(BOOK_SAMPLES[0]?.code ?? '');
  const selectedBook = BOOK_SAMPLES.find((b) => b.code === selectedCode) ?? BOOK_SAMPLES[0];

  return (
    <div className="space-y-6">
      <PageHeader
        title="Split-Pane Master-Detail Layout"
        subtitle="1px divide-x separator for list selection and inspector details without nested cards."
      />

      <div className="grid grid-cols-1 divide-y divide-slate-200 border-y border-slate-200 lg:grid-cols-12 lg:divide-x lg:divide-y-0">
        {/* Master list */}
        <div className="lg:col-span-5">
          <div className="border-b border-slate-200 bg-slate-50 px-3 py-2 text-xs font-semibold uppercase tracking-wider text-slate-600">
            Trading Books ({BOOK_SAMPLES.length})
          </div>
          <ul className="divide-y divide-slate-200">
            {BOOK_SAMPLES.map((book) => {
              const active = book.code === selectedBook?.code;
              return (
                <li key={book.code}>
                  <button
                    type="button"
                    onClick={() => setSelectedCode(book.code)}
                    className={`flex w-full items-center justify-between border-l-2 px-3 py-2.5 text-left transition-colors ${
                      active
                        ? 'border-blue-700 bg-slate-100'
                        : 'border-transparent bg-white hover:bg-slate-50'
                    }`}
                  >
                    <div>
                      <div className="font-mono text-sm font-semibold text-slate-900">
                        {book.code}
                      </div>
                      <div className="text-xs text-slate-600">Desk: {book.desk}</div>
                    </div>
                    <StatusBadge tone={book.stpEnabled ? 'info' : 'neutral'}>
                      {book.stpEnabled ? 'STP On' : '4-Eyes Only'}
                    </StatusBadge>
                  </button>
                </li>
              );
            })}
          </ul>
        </div>

        {/* Detail inspector */}
        <div className="bg-white p-5 lg:col-span-7">
          {selectedBook ? (
            <div className="space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 pb-3">
                <div>
                  <h3 className="font-mono text-base font-semibold text-slate-900">
                    {selectedBook.code}
                  </h3>
                  <p className="text-xs text-slate-600">
                    Book-level STP Policy (ADR-0003) • Desk {selectedBook.desk}
                  </p>
                </div>
                <Button variant="secondary">Edit Policy</Button>
              </div>

              <dl className="grid grid-cols-1 divide-y divide-slate-200 border-b border-slate-200 sm:grid-cols-2 sm:divide-x sm:divide-y-0">
                <div className="py-2.5 sm:pr-4">
                  <dt className="text-xs font-medium text-slate-600">STP Mode</dt>
                  <dd className="mt-1 text-sm font-semibold text-slate-900">
                    {selectedBook.stpEnabled ? 'Enabled within threshold' : 'Mandatory 4-Eyes'}
                  </dd>
                </div>
                <div className="py-2.5 sm:pl-4">
                  <dt className="text-xs font-medium text-slate-600">Max Auto-Approve (USD Eq.)</dt>
                  <dd className="mt-1 font-mono text-sm font-semibold tabular-nums text-slate-900">
                    {formatMoneyString(selectedBook.maxStpUsd, 'USD')}
                  </dd>
                </div>
              </dl>

              <p className="text-xs text-slate-600">
                Last configured by <code className="font-mono">{selectedBook.updatedBy}</code>
              </p>
            </div>
          ) : null}
        </div>
      </div>
    </div>
  );
}
