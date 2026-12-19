import type { components } from '../../api/generated/tfx-v1';

export type LimitStatus = components['schemas']['LimitStatus'];
export type LimitUtilizationStatus = components['schemas']['LimitUtilizationStatus'];
export type LimitBreachType = components['schemas']['LimitBreachType'];
export type CounterpartyLimitItem = components['schemas']['CounterpartyLimitResponse'];
export type CounterpartyLimitPage = components['schemas']['CounterpartyLimitPageResponse'];
export type CreateCounterpartyLimitRequest = components['schemas']['CreateCounterpartyLimitRequest'];
export type UpdateCounterpartyLimitRequest = components['schemas']['UpdateCounterpartyLimitRequest'];
export type LimitUtilizationItem = components['schemas']['LimitUtilizationResponse'];
export type LimitUtilizationPage = components['schemas']['LimitUtilizationPageResponse'];
export type LimitBreachEventItem = components['schemas']['LimitBreachEventResponse'];
export type LimitBreachEventPage = components['schemas']['LimitBreachEventPageResponse'];

export const LIMIT_TIER_LABELS: Record<number, string> = {
  1: 'Global',
  2: 'Regional',
  3: 'Country',
  4: 'Counterparty',
  5: 'Product',
};
