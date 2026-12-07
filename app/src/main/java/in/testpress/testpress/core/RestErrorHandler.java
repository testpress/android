package in.testpress.testpress.core;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import in.testpress.testpress.R;
import in.testpress.testpress.events.CustomErrorEvent;
import in.testpress.testpress.events.NetworkErrorEvent;
import in.testpress.testpress.events.RestAdapterErrorEvent;
import in.testpress.testpress.events.UnAuthorizedErrorEvent;
import com.squareup.otto.Bus;


import in.testpress.testpress.events.UnAuthorizedUserErrorEvent;
import in.testpress.testpress.models.TestpressApiErrorResponse;
import in.testpress.testpress.models.TestpressApiResponse;
import in.testpress.testpress.util.DebugLogManager;
import retrofit.ErrorHandler;
import retrofit.RetrofitError;

public class RestErrorHandler implements ErrorHandler {

    public static final int HTTP_NOT_FOUND = 404;
    public static final String HTTP_UNAUTHORIZED = "401 UNAUTHORIZED";
    public static final int INVALID_LOGIN_PARAMETERS = 101;

    private Bus bus;

    public RestErrorHandler(Bus bus) {
        this.bus = bus;
    }

    @Override
    public Throwable handleError(RetrofitError cause) {
        if(cause != null) {
            Integer status = cause.getResponse() != null ? cause.getResponse().getStatus() : null;
            DebugLogManager.logError(
                    "RestErrorHandler",
                    "RetrofitError kind=" + cause.getKind() + ", status=" + status + ", url=" + cause.getUrl(),
                    cause
            );
            if (cause.isNetworkError()) {
                bus.post(new NetworkErrorEvent(cause));
            } else if (isUnAuthorized(cause)) {
                bus.post(new UnAuthorizedErrorEvent(cause));
            } else if (isUnAuthorizedUser(cause)) {
                bus.post(new UnAuthorizedUserErrorEvent());
            } else {
                TestpressApiErrorResponse errorResponse = (TestpressApiErrorResponse) cause.getBodyAs(TestpressApiErrorResponse.class);
                if (errorResponse != null && errorResponse.getErrorCode() != null) {
                    bus.post(new CustomErrorEvent(errorResponse.getErrorCode(), errorResponse.getDetail(),
                            errorResponse.getTitle()));
                } else {
                    bus.post(new RestAdapterErrorEvent(cause));
                }
            }
        }

        // Example of how you'd check for a unauthorized result
        // if (cause != null && cause.getStatus() == 401) {
        //     return new UnauthorizedException(cause);
        // }

        // You could also put some generic error handling in here so you can start
        // getting analytics on error rates/etc. Perhaps ship your logs off to
        // Splunk, Loggly, etc

        return cause;
    }

    /**
     * If a user passes an incorrect username/password combo in we could
     * get a unauthorized error back from the API. On parse.com this means
     * we get back a HTTP 404 with an error as JSON in the body as such:
     *
     *  {
     *     code: 101,
     *     error: "invalid login parameters"
     *  }
     *
     *  }
     *
     * Therefore we need to check for the 101 and the 404.
     *
     * @param cause The initial error.
     * @return
     */
    private boolean isUnAuthorized(RetrofitError cause) {
        boolean authFailed = false;

        if(cause.getResponse() != null && cause.getResponse().getStatus() == HTTP_NOT_FOUND) {
            final ApiError err = (ApiError) cause.getBodyAs(ApiError.class);
            if(err != null && err.getCode() == INVALID_LOGIN_PARAMETERS) {
                authFailed = true;
            }
        }

        return authFailed;
    }

    private boolean isUnAuthorizedUser(RetrofitError cause) {
        return cause.getResponse() != null && cause.getResponse().getStatus() == 401;
    }
}
