const jsonHeaders = Object.freeze({
  "content-type": "application/json",
});

function response(status, body) {
  return Object.freeze({
    status,
    headers: jsonHeaders,
    body: Object.freeze(body),
  });
}

function apiError(status, error, code, message) {
  return response(status, {
    timestamp: new Date().toISOString(),
    status,
    error,
    code,
    message,
    path: "/api/login",
  });
}

export const loginResponses = Object.freeze({
  success: response(200, {
    access_token: "mock-access-token-not-valid-for-api",
    refresh_token: "mock-refresh-token-not-valid-for-api",
  }),
  missingCredentials: apiError(
    400,
    "Bad Request",
    "MISSING_CREDENTIALS",
    "Username and password are required",
  ),
  invalidCredentials: apiError(
    401,
    "Unauthorized",
    "INVALID_CREDENTIALS",
    "Username or password is incorrect",
  ),
  authenticationUnavailable: apiError(
    503,
    "Service Unavailable",
    "AUTHENTICATION_SERVICE_UNAVAILABLE",
    "Authentication service is temporarily unavailable",
  ),
  tokenGenerationFailed: apiError(
    500,
    "Internal Server Error",
    "TOKEN_GENERATION_FAILED",
    "Authentication tokens could not be generated",
  ),
});

export const reportedLoginCases = Object.freeze({
  validUsernameAndPassword: loginResponses.success,
  success: loginResponses.success,
  incorrectPassword: loginResponses.invalidCredentials,
  nonExistentUsername: loginResponses.invalidCredentials,
  missingPassword: loginResponses.missingCredentials,
  overlyLongPassword: loginResponses.missingCredentials,
  overlyLongUsername: loginResponses.invalidCredentials,
  emptyPassword: loginResponses.missingCredentials,
  emptyUsername: loginResponses.missingCredentials,
  malformedAuthorizationHeader: loginResponses.success,
  sqlInjectionInPassword: loginResponses.invalidCredentials,
  sqlInjectionInUsername: loginResponses.invalidCredentials,
});
