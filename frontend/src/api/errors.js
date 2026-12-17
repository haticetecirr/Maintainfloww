import { tr } from '../i18n/tr';

// Turns an API error ({ status, code, message, fieldErrors }) into Turkish texts.

export function errorMessage(error) {
  if (!error?.response) return tr.errors.NETWORK;
  const code = error.response.data?.code;
  if (code === 'VALIDATION_ERROR') {
    const fieldErrors = error.response.data?.fieldErrors ?? [];
    // A business rule without a form field, e.g. "technician has open work orders".
    const general = fieldErrors.find((f) => !f.field);
    if (general) return tr.fieldErrors[general.code] ?? tr.errors.VALIDATION_ERROR;
  }
  return tr.errors[code] ?? tr.errors.INTERNAL_ERROR;
}

/** Returns { fieldName: 'Turkish message' } for errors that belong to a form field. */
export function fieldErrorMessages(error) {
  const fieldErrors = error?.response?.data?.fieldErrors ?? [];
  const result = {};
  for (const fe of fieldErrors) {
    if (fe.field && !result[fe.field]) {
      result[fe.field] = tr.fieldErrors[fe.code] ?? tr.fieldErrors.default;
    }
  }
  return result;
}
