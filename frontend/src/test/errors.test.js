import { describe, expect, it } from 'vitest';
import { errorMessage, fieldErrorMessages } from '../api/errors';
import { tr } from '../i18n/tr';
import { apiError } from './utils';

describe('API error translation (NFR-9)', () => {
  it('maps error codes to Turkish messages', () => {
    expect(errorMessage(apiError(403, 'FORBIDDEN'))).toBe(tr.errors.FORBIDDEN);
    expect(errorMessage(apiError(409, 'CONCURRENT_MODIFICATION'))).toBe(tr.errors.CONCURRENT_MODIFICATION);
  });

  it('reports a network error when there is no response', () => {
    expect(errorMessage(new Error('Network Error'))).toBe(tr.errors.NETWORK);
  });

  it('maps field errors by rule', () => {
    const error = apiError(400, 'VALIDATION_ERROR', [
      { field: 'username', code: 'Duplicate', message: 'taken' },
      { field: 'fullName', code: 'NotBlank', message: 'blank' },
    ]);
    expect(fieldErrorMessages(error)).toEqual({
      username: tr.fieldErrors.Duplicate,
      fullName: tr.fieldErrors.NotBlank,
    });
  });

  it('uses the rule text for business errors without a field', () => {
    const error = apiError(400, 'VALIDATION_ERROR', [{ field: null, code: 'OpenWorkOrders', message: 'x' }]);
    expect(errorMessage(error)).toBe(tr.fieldErrors.OpenWorkOrders);
  });
});
