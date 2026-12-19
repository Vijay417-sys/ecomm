import axios from "axios";

// Reuse a submission after a refresh, timeout or dismissal on the same cart.
export function checkoutRequest(userId, cart, addressId, code) {
  const lines = cart.items
    .map((i) => [i.id, i.product.id, i.quantity])
    .sort((a, b) => a[0] - b[0]);
  const fingerprint = JSON.stringify([
    userId,
    lines,
    addressId,
    code,
    cart.total,
  ]);
  const previous = JSON.parse(
    sessionStorage.getItem("checkoutRequest") || "null",
  );
  const requestId =
    previous?.fingerprint === fingerprint
      ? previous.requestId
      : crypto.randomUUID();
  sessionStorage.setItem(
    "checkoutRequest",
    JSON.stringify({ fingerprint, requestId }),
  );
  return [
    "/api/orders",
    { addressId, code, requestId, expectedTotal: cart.total },
  ];
}

let loading;
async function loadCheckout() {
  if (window.Razorpay) return;
  loading ??= new Promise((resolve, reject) => {
    const script = document.createElement("script");
    script.src = "https://checkout.razorpay.com/v1/checkout.js";
    const timeout = setTimeout(fail, 15000);
    function fail() {
      clearTimeout(timeout);
      script.remove();
      loading = undefined;
      reject(new Error("Checkout unavailable. Retry from your order."));
    }
    script.onload = () => {
      clearTimeout(timeout);
      if (window.Razorpay) resolve();
      else fail();
    };
    script.onerror = fail;
    document.head.append(script);
  });
  return loading;
}
export function resultMessage(order) {
  if (order.payment.status === "PAID")
    return order.status === "CANCELLED"
      ? "Payment received but the order was cancelled. Contact support for a refund."
      : "Payment confirmed.";
  if (order.payment.status === "FAILED")
    return "Payment failed. Retry on this order.";
  return "Awaiting payment confirmation. Refresh the payment status before retrying.";
}

export async function pay(request, navigate) {
  const {
    data: { number, key, order_id, amount, currency },
  } = await axios.post(request[0], request[1], { timeout: 25000 });
  navigate("/orders/" + number);
  await loadCheckout();
  return new Promise((resolve, reject) => {
    let verifying = false,
      failed = false;
    const checkout = new window.Razorpay({
      key,
      order_id,
      amount,
      currency,
      name: "Everyday Finds",
      retry: { enabled: false },
      handler: async ({ razorpay_payment_id, razorpay_signature }) => {
        if (verifying) return;
        verifying = true;
        try {
          const { data } = await axios.post(
            "/api/payments/" + number + "/verify",
            { razorpay_payment_id, razorpay_signature },
            { timeout: 20000 },
          );
          resolve(resultMessage(data));
        } catch {
          reject(
            new Error(
              "Payment could not be verified. Check your order and Razorpay before retrying.",
            ),
          );
        }
      },
      modal: {
        ondismiss: () => {
          if (!verifying)
            resolve(
              failed
                ? "Payment failed. Retry on this order."
                : "Checkout cancelled. You can retry this order.",
            );
        },
      },
    });
    checkout.on?.("payment.failed", () => {
      if (!verifying) {
        failed = true;
        resolve("Payment failed. Retry on this order.");
      }
    });
    checkout.open();
  });
}
