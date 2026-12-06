package main

import (
	"bytes"
	"encoding/binary"
	"io"
	"net"
	"testing"
	"time"
)

func TestFrameCountsUTF8BytesAndUsesBigEndian(t *testing.T) {
	var output bytes.Buffer
	if err := writeFrame(&output, "工单😀"); err != nil {
		t.Fatal(err)
	}
	if got := binary.BigEndian.Uint32(output.Bytes()[:4]); got != uint32(len([]byte("工单😀"))) {
		t.Fatalf("header length = %d", got)
	}
	message, err := readFrame(&output)
	if err != nil || message != "工单😀" {
		t.Fatalf("readFrame() = %q, %v", message, err)
	}
}

func TestTricklingBytesDoNotRenewReadDeadline(t *testing.T) {
	server, client := net.Pipe()
	defer client.Close()
	done := make(chan struct{})
	go func() { serveConnection(server); close(done) }()
	started := time.Now()
	if _, err := client.Write([]byte{0, 0, 0, 100}); err != nil {
		t.Fatal(err)
	}
	for i := 0; i < 6; i++ {
		if _, err := client.Write([]byte("x")); err != nil {
			break
		}
		time.Sleep(400 * time.Millisecond)
	}
	select {
	case <-done:
	case <-time.After(500 * time.Millisecond):
		t.Fatal("new bytes must not renew the two-second deadline")
	}
	if elapsed := time.Since(started); elapsed < 1700*time.Millisecond || elapsed >= 3500*time.Millisecond {
		t.Fatalf("total deadline elapsed = %s", elapsed)
	}
}

func TestReadFrameHandlesFragmentedStream(t *testing.T) {
	left, right := net.Pipe()
	defer left.Close()
	defer right.Close()
	go func() {
		frame := []byte{0, 0, 0, 7, 'c', 'a', 's', 'e', '-', '4', '2'}
		for _, value := range frame {
			_, _ = left.Write([]byte{value})
		}
	}()
	message, err := readFrame(right)
	if err != nil || message != "case-42" {
		t.Fatalf("readFrame() = %q, %v", message, err)
	}
}

func TestReadFrameRejectsInvalidLengthsEncodingAndTruncation(t *testing.T) {
	cases := [][]byte{
		{0, 0, 0, 0},
		{0, 0, 4, 1},
		{0, 0, 0, 1, 0xff},
		{0, 0, 0, 4, 'a'},
	}
	for _, input := range cases {
		if _, err := readFrame(bytes.NewReader(input)); err == nil {
			t.Fatalf("readFrame(%v) unexpectedly succeeded", input)
		}
	}
	if _, err := readFrame(bytes.NewReader(nil)); err == nil || err == io.EOF {
		t.Fatalf("missing header error = %v", err)
	}
}

func TestWriteFrameRejectsEmptyAndOversizedPayloads(t *testing.T) {
	for _, message := range []string{"", string(bytes.Repeat([]byte("a"), maxFrameBytes+1))} {
		if err := writeFrame(io.Discard, message); err == nil {
			t.Fatalf("writeFrame length %d unexpectedly succeeded", len(message))
		}
	}
}

type oneByteWriter struct{ bytes.Buffer }

func (w *oneByteWriter) Write(p []byte) (int, error) { return w.Buffer.Write(p[:min(1, len(p))]) }

type zeroWriter struct{}

func (zeroWriter) Write(p []byte) (int, error) { return 0, nil }

func TestWriteFrameHandlesShortWritesAndRejectsZeroProgress(t *testing.T) {
	writer := &oneByteWriter{}
	if err := writeFrame(writer, "工单😀"); err != nil {
		t.Fatal(err)
	}
	got, err := readFrame(&writer.Buffer)
	if err != nil || got != "工单😀" {
		t.Fatalf("short writer got %q %v", got, err)
	}
	if err := writeFrame(zeroWriter{}, "case-42"); err != io.ErrShortWrite {
		t.Fatalf("zero-progress write: %v", err)
	}
}
