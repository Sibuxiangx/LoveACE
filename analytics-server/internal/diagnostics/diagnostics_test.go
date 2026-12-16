package diagnostics

import "testing"

func TestSensitiveGuard(t *testing.T) {
	if !HasSensitiveText("password=secret123") {
		t.Fatal("expected password=secret123 to be flagged")
	}
	if HasSensitiveText("password=<Password> cookie:<Cookie> svpn_rand_code= mitm=") {
		t.Fatal("placeholders and empty values should be allowed")
	}
	if !HasSensitiveText("<TwfID>728cd31bc89a7a1c</TwfID>") {
		t.Fatal("expected XML TwfID to be flagged")
	}
	if HasSensitiveText("Content-Type=application/x-www-form-urlencoded") {
		t.Fatal("pure alpha header value should be allowed")
	}
	if !HasSensitiveText("tok=abcdef0123456789abcdef0123456789abcdef012345") {
		t.Fatal("long alphanumeric+digit token should be flagged")
	}
}
