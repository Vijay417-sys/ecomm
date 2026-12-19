// Expose only the signed webhook route through the local development tunnel.
import { createServer } from "node:http";

const port = Number(process.env.SPRING_PORT || 5050);
if (!Number.isInteger(port) || port < 1 || port > 65535 || port === 5051)
  throw new Error("Invalid Spring port");
const path = "/api/payments/webhook";
createServer(async (req, res) => {
  const finish = (status) => res.writeHead(status).end();
  if (req.method !== "POST" || req.url !== path) return finish(404);
  const signature = req.headers["x-razorpay-signature"];
  if (!/^[a-f0-9]{64}$/i.test(signature || "")) return finish(400);
  const headers = {
    "content-type": "application/json",
    "x-razorpay-signature": signature,
  };
  const event = req.headers["x-razorpay-event-id"];
  if (event) headers["x-razorpay-event-id"] = event;
  try {
    const chunks = [];
    let size = 0;
    for await (const chunk of req) {
      size += chunk.length;
      if (size > 1024 * 1024) return finish(413);
      chunks.push(chunk);
    }
    const response = await fetch(`http://127.0.0.1:${port}` + path, {
      method: "POST",
      headers,
      body: Buffer.concat(chunks),
      redirect: "error",
      signal: AbortSignal.timeout(10000),
    });
    await response.body?.cancel();
    console.log("Webhook HTTP", response.status);
    finish(response.status);
  } catch {
    finish(502);
  }
}).listen(5051, "127.0.0.1", () =>
  console.log("Webhook relay on 127.0.0.1:5051"),
);
