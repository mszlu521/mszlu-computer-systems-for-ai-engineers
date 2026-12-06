import { createServer } from "node:http";
import { pathToFileURL } from "node:url";

export function createHandler({ onSlowFinished = () => {} } = {}) {
  return (request, response) => {
    if (request.method === "GET" && request.url === "/slow") {
      setTimeout(() => {
        process.stderr.write("slow stage=response-attempt\n");
        onSlowFinished();
        response.writeHead(200, { "content-type": "text/plain; charset=utf-8" });
        response.end("slow-finished\n");
      }, 500);
      return;
    }

    if (request.method === "GET" && request.url === "/health") {
      response.writeHead(200, { "content-type": "text/plain; charset=utf-8" });
      response.end("local-ok\n");
      return;
    }

    response.writeHead(404, { "content-type": "text/plain; charset=utf-8" });
    response.end("not found\n");
  };
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const port = Number(process.argv[2] ?? 18765);
  const server = createServer(createHandler());
  server.listen(port, "127.0.0.1", () => {
    process.stdout.write(`listening on http://127.0.0.1:${port}; press Ctrl+C to stop\n`);
  });
}
