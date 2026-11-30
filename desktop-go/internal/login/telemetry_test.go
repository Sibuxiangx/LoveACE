package login

import (
	"fmt"
	"testing"

	"github.com/Sibuxiangx/loveace-go/core/errs"
)

// The reason sent with login_failed is one of a fixed set; the school's own text never is.
func TestTelemetryReasonIsFixed(t *testing.T) {
	tests := []struct {
		err  error
		want string
	}{
		{errs.NewInvalidCredentials(), "credentials"},
		{errs.NewMaybeAttacked(), "throttled"},
		{errs.NewThrottled(1000), "throttled"},
		{errs.NewPasswordChangeRequired(), "password_change_required"},
		{errs.NewNetwork("dial tcp 10.0.0.1: refused"), "network"},
		{errs.NewTimeout(3000), "network"},
		{errs.NewTemporarilyUnavailable("gateway login failed"), "network"},
		{errs.NewNonAsciiCredential("id"), "other"},
		{fmt.Errorf("wrapped: %w", errs.NewInvalidCredentials()), "credentials"},
		{fmt.Errorf("plain text from the school"), "other"},
	}
	for _, tt := range tests {
		if got := telemetryReason(tt.err); got != tt.want {
			t.Errorf("telemetryReason(%v) = %q, want %q", tt.err, got, tt.want)
		}
	}
}
