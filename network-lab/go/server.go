package main

import (
	"fmt"
	"log"
	"net/http"
	"os"
	"time"
)

func handler(w http.ResponseWriter, r *http.Request) {
	newHandler(nil)(w, r)
}

func newHandler(onSlowFinished func()) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		if r.Method == http.MethodGet && r.URL.Path == "/slow" {
			time.Sleep(500 * time.Millisecond)
			log.Print("slow stage=response-attempt")
			if onSlowFinished != nil {
				onSlowFinished()
			}
			w.Header().Set("Content-Type", "text/plain; charset=utf-8")
			w.WriteHeader(http.StatusOK)
			_, _ = fmt.Fprintln(w, "slow-finished")
			return
		}
		if r.Method == http.MethodGet && r.URL.Path == "/health" {
			w.Header().Set("Content-Type", "text/plain; charset=utf-8")
			w.WriteHeader(http.StatusOK)
			_, _ = fmt.Fprintln(w, "local-ok")
			return
		}
		w.Header().Set("Content-Type", "text/plain; charset=utf-8")
		http.Error(w, "not found", http.StatusNotFound)
	}
}

func main() {
	port := "18765"
	if len(os.Args) > 1 {
		port = os.Args[1]
	}
	address := "127.0.0.1:" + port
	http.HandleFunc("/", handler)
	log.Printf("listening on http://%s; press Ctrl+C to stop", address)
	if err := http.ListenAndServe(address, nil); err != nil {
		log.Fatal(err)
	}
}
