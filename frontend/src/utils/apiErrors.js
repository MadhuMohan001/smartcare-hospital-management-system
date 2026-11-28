export function getApiErrorMessage(error, fallback = "Something went wrong. Please try again.") {
  const body = error?.response?.data;
  const validationMessages = body?.validationErrors
    ? Object.values(body.validationErrors).filter(Boolean)
    : [];

  if (validationMessages.length) return validationMessages.join(" ");
  if (body?.message) return body.message;
  if (!error?.response && (error?.request || error?.code === "ERR_NETWORK")) {
    return "Could not reach SmartCare. Check your connection and try again.";
  }
  if (error?.message && !error.message.includes("status code")) return error.message;
  return fallback;
}
