const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentDeleted } = require("firebase-functions/v2/firestore");
const { defineSecret } = require("firebase-functions/params");
const admin = require("firebase-admin");
const nodemailer = require("nodemailer");

admin.initializeApp();

const SENDER_EMAIL = "takashikawashima33@gmail.com";
const GMAIL_APP_PASSWORD = defineSecret("GMAIL_APP_PASSWORD");

/**
 * Cloud Function to delete Firebase Auth user when deleted from admin panel.
 */
exports.deleteAuthUserOnFirestoreDelete = onDocumentDeleted(
    "users/{userId}",
    async (event) => {
        const userId = event.params.userId;
        try {
            await admin.auth().deleteUser(userId);
            console.log(`Successfully deleted auth user: ${userId}`);
        } catch (error) {
            console.error(`Error deleting auth user ${userId}:`, error);
        }
    }
);

/**
 * Cloud Function to update order payment status to paid
 * after client-side Firebase Phone Auth verification succeeds.
 */
exports.verifyPaymentOtp = onCall(async (request) => {
    const { orderId, paymentMethod, last4 } = request.data || {};

    if (!orderId || !paymentMethod) {
        throw new HttpsError("invalid-argument", "Missing required fields.");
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
        throw new HttpsError("internal", error.message);
    }
});

/**
 * Cloud Function to send a branded HTML verification email via Gmail SMTP.
 */
exports.sendCustomVerificationEmail = onCall(
    { secrets: [GMAIL_APP_PASSWORD] },
    async (request) => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "User must be signed in.");
        }

        const email = request.auth.token.email;
        const displayName = request.data?.displayName || "Foodie";

        if (!email) {
            throw new HttpsError("invalid-argument", "No email found for user.");
        }

        try {
            const verificationLink = await admin
                .auth()
                .generateEmailVerificationLink(email);

            const transporter = nodemailer.createTransport({
                service: "gmail",
                auth: {
                    user: SENDER_EMAIL,
                    pass: GMAIL_APP_PASSWORD.value(),
                },
            });

            const htmlBody = `
                <div style="background-color: #F4F2EF; padding: 32px 16px; font-family: Arial, Helvetica, sans-serif;">
                    <div style="max-width: 480px; margin: 0 auto; background-color: #FFFFFF; border-radius: 16px; padding: 36px 28px; text-align: center; box-shadow: 0 2px 8px rgba(0,0,0,0.04);">

                        <div style="width: 72px; height: 72px; line-height: 72px; border-radius: 50%; background-color: #FFF3E6; color: #E95322; font-size: 24px; font-weight: bold; margin: 0 auto 20px auto;">
                            FD
                        </div>

                        <h2 style="margin: 0 0 14px 0; font-size: 22px; font-weight: 700; color: #1F1F1F;">
                            Is that you?
                        </h2>

                        <p style="margin: 0 0 8px 0; font-size: 14px; line-height: 1.5; color: #4A4A4A;">
                            Someone used this address to create a <strong>FoodDash</strong> account:
                        </p>

                        <p style="margin: 0 0 20px 0; font-size: 14px; font-weight: 700; color: #1A56DB;">
                            ${email}
                        </p>

                        <p style="margin: 0 0 28px 0; font-size: 13px; line-height: 1.6; color: #555555;">
                            Hi <strong>${displayName}</strong> — tap the button below to confirm it was you and verify your email for FoodDash. This works even if you're opening this on another device or browser.
                        </p>

                        <a href="${verificationLink}"
                           style="display: block; width: 100%; box-sizing: border-box; background-color: #E95322; color: #FFFFFF; text-decoration: none; padding: 14px 20px; border-radius: 10px; font-size: 15px; font-weight: 700;">
                            Yes, this is me — verify my email
                        </a>

                        <p style="margin: 22px 0 0 0; font-size: 11px; line-height: 1.5; color: #888888; word-break: break-all;">
                            Button not working? Copy and paste this link:<br/>
                            <a href="${verificationLink}" style="color: #E95322;">${verificationLink}</a>
                        </p>

                    </div>
                </div>
            `;

            const info = await transporter.sendMail({
                from: `"Food Dash" <${SENDER_EMAIL}>`,
                to: email,
                subject: "Verify your email for FoodDash",
                html: htmlBody,
            });

            console.log("Verification email sent:", info.messageId, "to:", email);
            return { success: true };
        } catch (error) {
            console.error("sendCustomVerificationEmail failed:", error);
            throw new HttpsError("internal", error.message || "Failed to send verification email.");
        }
    }
);