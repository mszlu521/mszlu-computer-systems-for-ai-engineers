package main

import (
	"io"
	"net/http"
	"net/http/httptest"
	"testing"
	"time"
)

func TestHealthReturnsOK(t *testing.T) {
	req := httptest.NewRequest(http.MethodGet, "/health", nil)
	res := httptest.NewRecorder()
	handler(res, req)
	if res.Code != http.StatusOK || res.Body.String() != "local-ok\n" {
		t.Fatalf("got status %d and body %q", res.Code, res.Body.String())
	}
}

func TestUnknownPathReturnsNotFound(t *testing.T) {
	req := httptest.NewRequest(http.MethodGet, "/missing", nil)
	res := httptest.NewRecorder()
	handler(res, req)
	if res.Code != http.StatusNotFound {
		t.Fatalf("got status %d, want 404", res.Code)
	}
}

func TestClientTimeoutDoesNotStopHandler(t *testing.T) {
	slowFinished := make(chan struct{})
	server := httptest.NewServer(newHandler(func() { close(slowFinished) }))
	defer server.Close()
	client := &http.Client{Timeout: 100 * time.Millisecond}
	if _, err := client.Get(server.URL + "/slow"); err == nil {
		t.Fatal("slow request unexpectedly completed before client timeout")
	}
	select {
	case <-slowFinished:
	case <-time.After(2 * time.Second):
		t.Fatal("server handler did not finish after client timeout")
	}
	deadline := time.Now().Add(2 * time.Second)
	for {
		response, err := http.Get(server.URL + "/health")
		if err == nil {
			body, _ := io.ReadAll(response.Body)
			response.Body.Close()
			if response.StatusCode == http.StatusOK && string(body) == "local-ok\n" {
				return
			}
		}
		if time.Now().After(deadline) {
			t.Fatalf("server did not recover after client timeout: %v", err)
		}
		time.Sleep(20 * time.Millisecond)
	}
}
