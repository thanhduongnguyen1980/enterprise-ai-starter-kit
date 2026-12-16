export interface FieldValidationError {
  field: string;
  message: string;
}

export interface ProblemDetailPayload {
  type: string;
  title: string;
  status: number;
  detail: string;
  instance: string;
  errorCode: string;
  traceId: string;
  errors: FieldValidationError[];
}

export class ApiProblemError extends Error {
  readonly problem: ProblemDetailPayload;

  constructor(problem: ProblemDetailPayload) {
    super(problem.detail || problem.title);
    this.name = 'ApiProblemError';
    this.problem = problem;
  }
}

export function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

export function parseProblemDetail(
  raw: unknown,
  fallbackStatus: number,
  fallbackInstance: string,
  fallbackTraceId = 'unknown',
): ProblemDetailPayload {
  if (!isRecord(raw)) {
    if (fallbackStatus === 504) {
      return {
        type: 'https://errors.enterprise.internal/gateway-timeout',
        title: 'Backend Request Timed Out',
        status: 504,
        detail:
          'The backend server took too long to respond and timed out. If the server is waking up, please wait a moment and try again.',
        instance: fallbackInstance,
        errorCode: 'GATEWAY_TIMEOUT',
        traceId: fallbackTraceId,
        errors: [],
      };
    }

    return {
      type: 'https://errors.enterprise.internal/internal-server-error',
      title: 'Request Failed',
      status: fallbackStatus,
      detail: 'Unable to complete request. Reference the traceId when contacting support.',
      instance: fallbackInstance,
      errorCode: 'INTERNAL_SERVER_ERROR',
      traceId: fallbackTraceId,
      errors: [],
    };
  }

  const rawErrors = Array.isArray(raw.errors) ? raw.errors : [];
  const errors: FieldValidationError[] = rawErrors
    .filter(isRecord)
    .filter((e): e is Record<string, unknown> => typeof e.field === 'string' && typeof e.message === 'string')
    .map((e) => ({ field: String(e.field), message: String(e.message) }));

  return {
    type: typeof raw.type === 'string' ? raw.type : 'https://errors.enterprise.internal/internal-server-error',
    title: typeof raw.title === 'string' ? raw.title : 'Request Failed',
    status: typeof raw.status === 'number' ? raw.status : fallbackStatus,
    detail: typeof raw.detail === 'string' ? raw.detail : 'Request could not be processed.',
    instance: typeof raw.instance === 'string' ? raw.instance : fallbackInstance,
    errorCode: typeof raw.errorCode === 'string' ? raw.errorCode : 'INTERNAL_SERVER_ERROR',
    traceId: typeof raw.traceId === 'string' && raw.traceId.length > 0 ? raw.traceId : fallbackTraceId,
    errors,
  };
}

export function mapFieldErrors(errors: readonly FieldValidationError[]): Record<string, string> {
  const result: Record<string, string> = {};
  for (const err of errors) {
    if (!(err.field in result)) {
      result[err.field] = err.message;
    }
  }
  return result;
}

export function createNetworkProblem(
  title: string,
  detail: string,
  instance: string,
): ProblemDetailPayload {
  return {
    type: 'https://errors.enterprise.internal/network-error',
    title,
    status: 0,
    detail,
    instance,
    errorCode: 'NETWORK_ERROR',
    traceId: 'client-network',
    errors: [],
  };
}

export function createTimeoutProblem(
  title: string,
  detail: string,
  instance: string,
): ProblemDetailPayload {
  return {
    type: 'https://errors.enterprise.internal/request-timeout',
    title,
    status: 504,
    detail,
    instance,
    errorCode: 'REQUEST_TIMEOUT',
    traceId: 'client-timeout',
    errors: [],
  };
}

export function isBackendTimeoutOrUnavailable(problem: ProblemDetailPayload): boolean {
  return (
    problem.errorCode === 'REQUEST_TIMEOUT' ||
    problem.errorCode === 'GATEWAY_TIMEOUT' ||
    problem.errorCode === 'SERVICE_UNAVAILABLE' ||
    problem.status === 504 ||
    problem.status === 502 ||
    problem.status === 503
  );
}

export function createClientValidationProblem(
  detail: string,
  instance: string,
  errors: FieldValidationError[] = [],
): ProblemDetailPayload {
  return {
    type: 'https://errors.enterprise.internal/validation-failed',
    title: 'Validation Failed',
    status: 400,
    detail,
    instance,
    errorCode: 'VALIDATION_ERROR',
    traceId: 'client-validation',
    errors,
  };
}

export function toProblemDetail(
  error: unknown,
  fallbackTitle: string,
  fallbackDetail: string,
  instance: string,
): ProblemDetailPayload {
  if (error instanceof ApiProblemError) {
    return error.problem;
  }
  return createNetworkProblem(fallbackTitle, fallbackDetail, instance);
}
