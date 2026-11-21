const functions = require("firebase-functions");
const admin = require("firebase-admin");
admin.initializeApp();

/**
 * Cloud Function to delete Firebase Auth user when deleted from admin panel.
 */
exports.deleteAuthUserOnFirestoreDelete = functions.firestore
    .document("users/{userId}")
    .onDelete(async (snap, context) => {
        const userId = context.params.userId;
        try {
            await admin.auth().deleteUser(userId);
            console.log(`Successfully deleted auth user: ${userId}`);
        } catch (error) {
            console.error(`Error deleting auth user ${userId}:`, error);
        }
    });

/**
 * Cloud Function to update order payment status to paid
 * after client-side Firebase Phone Auth verification succeeds.
 */
exports.verifyPaymentOtp = functions.https.onCall(async (data, context) => {
    const { orderId, paymentMethod, last4 } = data;

    if (!orderId || !paymentMethod) {
        throw new functions.https.HttpsError("invalid-argument", "Missing required fields.");
    }

    try {
        const updateData = {
            paymentStatus: "paid",
            paymentMethod: paymentMethod,
            paidAt: admin.firestore.FieldValue.serverTimestamp(),
        };

        if (last4) {
            updateData.last4 = last4;
        }

        await admin.firestore().collection("orders").doc(orderId).update(updateData);
        return { success: true };
    } catch (error) {
        throw new functions.https.HttpsError("internal", error.message);
    }
});