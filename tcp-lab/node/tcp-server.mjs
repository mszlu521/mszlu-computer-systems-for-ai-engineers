import net from "node:net";
import { pathToFileURL } from "node:url";

export const MAX_FRAME_BYTES = 1024;

export function createFrame(message) {
  if (typeof message !== "string") throw new TypeError("message must be a string");
  const payload = Buffer.from(message, "utf8");
  if (payload.length < 1 || payload.length > MAX_FRAME_BYTES) {
    throw new RangeError(`frame length must be between 1 and ${MAX_FRAME_BYTES} bytes`);
  }
  const frame = Buffer.allocUnsafe(4 + payload.length);
  frame.writeUInt32BE(payload.length, 0);
  payload.copy(frame, 4);
  return frame;
}

export function parseFrame(frame) {
  if (frame.length < 4) throw new Error("peer closed before the frame header was complete");
  const size = frame.readUInt32BE(0);
  if (size < 1 || size > MAX_FRAME_BYTES) throw new RangeError("invalid frame length");
  if (frame.length !== size + 4) throw new Error("frame payload length does not match its header");
  const payload = frame.subarray(4);
  const decoded = payload.toString("utf8");
  if (!Buffer.from(decoded, "utf8").equals(payload)) throw new Error("frame payload is not valid UTF-8");
  return decoded;
}

export function startTcpServer(port = 18766) {
  const server = net.createServer((socket) => {
    const deadline = setTimeout(() => socket.destroy(new Error("frame read deadline exceeded")), 2000);
    socket.once("close", () => clearTimeout(deadline));
    let buffer = Buffer.alloc(0);
    let expectedBytes = null;
    let responseSent = false;
    socket.on("data", (chunk) => {
      if (responseSent) {
        socket.destroy(new Error("only one frame is allowed per connection"));
        return;
      }
      if (buffer.length + chunk.length > MAX_FRAME_BYTES + 4) {
        socket.destroy(new Error("buffer exceeds one maximum frame"));
        return;
      }
      buffer = Buffer.concat([buffer, chunk]);
      if (expectedBytes === null && buffer.length >= 4) {
        const size = buffer.readUInt32BE(0);
        if (size < 1 || size > MAX_FRAME_BYTES) {
          socket.destroy(new Error("invalid frame length"));
          return;
        }
        expectedBytes = size + 4;
      }
      if (expectedBytes !== null && buffer.length > expectedBytes) {
        socket.destroy(new Error("only one frame is allowed per connection"));
        return;
      }
      if (expectedBytes !== null && buffer.length === expectedBytes) {
        try {
          const message = parseFrame(buffer.subarray(0, expectedBytes));
          responseSent = true;
          clearTimeout(deadline);
          socket.end(createFrame(message));
        } catch (error) {
          socket.destroy(error);
        }
      }
    });
    socket.on("error", (error) => process.stderr.write(`rejected TCP frame: ${error.message}\n`));
    socket.on("end", () => {
      if (!responseSent && (expectedBytes === null || buffer.length < expectedBytes)) {
        socket.destroy(new Error("peer closed before the frame was complete"));
      }
    });
  });
  server.listen(port, "127.0.0.1", () => {
    process.stdout.write(`listening on 127.0.0.1:${server.address().port}; press Ctrl+C to stop\n`);
  });
  return server;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  startTcpServer(Number(process.argv[2] ?? 18766));
}
