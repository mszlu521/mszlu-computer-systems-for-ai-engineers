package main

import (
	"encoding/binary"
	"errors"
	"fmt"
	"io"
	"log"
	"net"
	"os"
	"strconv"
	"time"
	"unicode/utf8"
)

const maxFrameBytes = 1024

func readFrame(reader io.Reader) (string, error) {
	var header [4]byte
	if _, err := io.ReadFull(reader, header[:]); err != nil {
		return "", fmt.Errorf("read frame header: %w", err)
	}
	size := binary.BigEndian.Uint32(header[:])
	if size < 1 || size > maxFrameBytes {
		return "", errors.New("frame length is outside 1..1024 bytes")
	}
	payload := make([]byte, size)
	if _, err := io.ReadFull(reader, payload); err != nil {
		return "", fmt.Errorf("read frame payload: %w", err)
	}
	if !utf8.Valid(payload) {
		return "", errors.New("frame payload is not valid UTF-8")
	}
	return string(payload), nil
}

func writeFrame(writer io.Writer, message string) error {
	payload := []byte(message)
	if len(payload) < 1 || len(payload) > maxFrameBytes {
		return errors.New("frame length is outside 1..1024 bytes")
	}
	var header [4]byte
	binary.BigEndian.PutUint32(header[:], uint32(len(payload)))
	if err := writeAll(writer, header[:]); err != nil {
		return err
	}
	return writeAll(writer, payload)
}

func writeAll(writer io.Writer, data []byte) error {
	for len(data) > 0 {
		written, err := writer.Write(data)
		if err != nil {
			return err
		}
		if written == 0 {
			return io.ErrShortWrite
		}
		data = data[written:]
	}
	return nil
}

func serveConnection(connection net.Conn) {
	defer connection.Close()
	_ = connection.SetDeadline(time.Now().Add(2 * time.Second))
	message, err := readFrame(connection)
	if err == nil {
		err = writeFrame(connection, message)
	}
	if err != nil {
		log.Printf("rejected TCP frame: %v", err)
	}
}

func main() {
	port := 18766
	if len(os.Args) > 1 {
		parsed, err := strconv.Atoi(os.Args[1])
		if err != nil || parsed < 0 || parsed > 65535 {
			log.Fatal("port must be between 0 and 65535")
		}
		port = parsed
	}
	listener, err := net.Listen("tcp", net.JoinHostPort("127.0.0.1", strconv.Itoa(port)))
	if err != nil {
		log.Fatal(err)
	}
	defer listener.Close()
	fmt.Printf("listening on %s; press Ctrl+C to stop\n", listener.Addr())
	for {
		connection, err := listener.Accept()
		if err != nil {
			log.Fatal(err)
		}
		go serveConnection(connection)
	}
}
