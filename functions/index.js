const { onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { logger } = require("firebase-functions");
const admin = require("firebase-admin");

admin.initializeApp();

const STATUS_MESSAGES = {
  "Confirmed": "Aapka order confirm ho gaya hai.",
  "Processing": "Aapka order tayyar kiya ja raha hai.",
  "Shipped": "Aapka order dispatch ho chuka hai. Delivery ke liye jald aap tak pohanch jayega.",
  "Out for Delivery": "Aapka order delivery ke liye nikal chuka hai aur jald aap tak pohanch jayega. Barah-e-karam delivery receive karne ke liye available rahen.",
  "Delivered": "Aapka order deliver ho gaya hai. Nexora se shopping ka shukriya!",
  "Cancelled": "Aapka order cancel kar diya gaya hai."
};

exports.notifyOrderStatusChange = onDocumentUpdated("orders/{orderId}", async (event) => {
  const before = event.data.before.data();
  const after = event.data.after.data();
  if (!before || !after || before.status === after.status) return;

  const uid = after.userId;
  const orderId = event.params.orderId;
  const status = after.status;
  if (typeof uid !== "string" || !uid || typeof status !== "string") {
    logger.warn("Order notification skipped: missing userId or status", { orderId });
    return;
  }

  const tokenSnapshot = await admin.firestore()
    .collection("users").doc(uid).collection("fcmTokens").get();
  const tokenDocs = tokenSnapshot.docs.filter((doc) =>
    typeof doc.get("token") === "string" && doc.get("token").length > 20
  );
  if (tokenDocs.length === 0) {
    logger.info("No registered Nexora devices for order", { orderId, uid });
    return;
  }

  const body = STATUS_MESSAGES[status] || `Aapke order ka status update ho gaya hai: ${status}`;
  for (let start = 0; start < tokenDocs.length; start += 500) {
    const batch = tokenDocs.slice(start, start + 500);
    const response = await admin.messaging().sendEachForMulticast({
      tokens: batch.map((doc) => doc.get("token")),
      notification: {
        title: `Nexora order #${orderId.slice(-6)}`,
        body
      },
      data: {
        orderId,
        status
      },
      android: {
        priority: "high",
        notification: {
          channelId: "nexora_orders"
        }
      }
    });

    const invalid = [];
    response.responses.forEach((result, index) => {
      if (!result.success) {
        const code = result.error && result.error.code;
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-registration-token"
        ) invalid.push(batch[index].ref);
        else logger.warn("FCM delivery failed", { orderId, code });
      }
    });
    if (invalid.length) {
      const writer = admin.firestore().batch();
      invalid.forEach((ref) => writer.delete(ref));
      await writer.commit();
    }
  }
});
