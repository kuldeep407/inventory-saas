package com.inventory.saas.payment;

import com.inventory.saas.exception.BadRequestException;
import com.razorpay.Payment;
import com.razorpay.PaymentLink;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Component
public class RazorpaySdkGateway implements RazorpayGateway {

    @Value("${razorpay.key-id:}")
    private String keyId;

    @Value("${razorpay.key-secret:}")
    private String keySecret;

    @Override
    public boolean isConfigured() {
        return StringUtils.hasText(keyId) && StringUtils.hasText(keySecret);
    }

    @Override
    public CreateLinkResult createPaymentLink(CreateLinkCommand command) {
        assertCredentialsConfigured();
        String currency = StringUtils.hasText(command.currency())
                ? command.currency().trim().toUpperCase(Locale.ROOT)
                : "INR";
        if (!"INR".equals(currency)) {
            throw new BadRequestException("Razorpay Payment Links only support INR currency.");
        }

        try {
            RazorpayClient client = new RazorpayClient(keyId.trim(), keySecret.trim());

            long amountInPaise = command.amount()
                    .setScale(2, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100))
                    .longValueExact();

            String referenceId = command.orderNumber() + "-" + UUID.randomUUID().toString().substring(0, 8);
            long expireByEpoch = Instant.now().plus(7, ChronoUnit.DAYS).getEpochSecond();

            JSONObject request = new JSONObject();
            request.put("amount", amountInPaise);
            request.put("currency", "INR");
            request.put("accept_partial", false);
            request.put("reference_id", referenceId);
            request.put("description", command.description());
            request.put("expire_by", expireByEpoch);

            JSONObject customer = new JSONObject();
            customer.put("name", StringUtils.hasText(command.customerName()) ? command.customerName() : "Customer");
            if (StringUtils.hasText(command.customerEmail())) {
                customer.put("email", command.customerEmail().trim());
            }
            if (StringUtils.hasText(command.customerPhone())) {
                customer.put("contact", command.customerPhone().trim());
            }
            request.put("customer", customer);

            JSONObject notify = new JSONObject();
            notify.put("sms", false);
            notify.put("email", false);
            request.put("notify", notify);

            if (StringUtils.hasText(command.callbackUrl())
                    && (command.callbackUrl().startsWith("http://") || command.callbackUrl().startsWith("https://"))) {
                request.put("callback_url", command.callbackUrl().trim());
                request.put("callback_method", "get");
            }

            JSONObject notes = new JSONObject();
            notes.put("companyId", command.companyId().toString());
            notes.put("orderId", command.orderId().toString());
            notes.put("orderNumber", command.orderNumber());
            request.put("notes", notes);

            PaymentLink paymentLink = client.paymentLink.create(request);

            String linkId = paymentLink.get("id");
            String shortUrl = paymentLink.get("short_url");
            String status = paymentLink.get("status");
            Object expireByVal = paymentLink.has("expire_by") ? paymentLink.get("expire_by") : null;
            Instant expiresAt = expireByVal instanceof Number
                    ? Instant.ofEpochSecond(((Number) expireByVal).longValue())
                    : Instant.ofEpochSecond(expireByEpoch);

            return new CreateLinkResult(
                    linkId,
                    shortUrl,
                    status != null ? status.toUpperCase(Locale.ROOT) : "CREATED",
                    expiresAt
            );
        } catch (RazorpayException ex) {
            log.error("Razorpay payment link creation failed for order {}: {}", command.orderNumber(), ex.getMessage());
            throw new BadRequestException("Razorpay payment link creation failed: " + ex.getMessage());
        }
    }

    @Override
    public FetchLinkStatusResult fetchPaymentLinkStatus(String razorpayLinkId) {
        assertCredentialsConfigured();
        if (!StringUtils.hasText(razorpayLinkId)) {
            throw new BadRequestException("Razorpay payment link ID is required.");
        }
        try {
            RazorpayClient client = new RazorpayClient(keyId.trim(), keySecret.trim());
            PaymentLink paymentLink = client.paymentLink.fetch(razorpayLinkId.trim());

            String id = paymentLink.get("id");
            String status = paymentLink.has("status") ? paymentLink.get("status").toString().toUpperCase(Locale.ROOT) : "CREATED";
            long amountSubunits = paymentLink.has("amount") && paymentLink.get("amount") instanceof Number
                    ? ((Number) paymentLink.get("amount")).longValue() : 0L;
            long amountPaidSubunits = paymentLink.has("amount_paid") && paymentLink.get("amount_paid") instanceof Number
                    ? ((Number) paymentLink.get("amount_paid")).longValue() : 0L;
            String currency = paymentLink.has("currency") && paymentLink.get("currency") != null
                    ? paymentLink.get("currency").toString().toUpperCase(Locale.ROOT) : "INR";

            List<FetchedPaymentResult> fetchedPayments = new ArrayList<>();
            Object paymentsRaw = paymentLink.has("payments") ? paymentLink.get("payments") : null;
            if (paymentsRaw instanceof JSONArray paymentsArr) {
                for (int i = 0; i < paymentsArr.length(); i++) {
                    JSONObject pObj = paymentsArr.optJSONObject(i);
                    if (pObj == null) {
                        continue;
                    }
                    String paymentId = pObj.optString("payment_id", pObj.optString("id", ""));
                    if (StringUtils.hasText(paymentId)) {
                        fetchedPayments.add(fetchPaymentWithClient(client, paymentId));
                    }
                }
            }

            return new FetchLinkStatusResult(
                    id,
                    status,
                    amountSubunits,
                    amountPaidSubunits,
                    currency,
                    fetchedPayments
            );
        } catch (RazorpayException ex) {
            log.error("Failed to fetch Razorpay payment link {}: {}", razorpayLinkId, ex.getMessage());
            throw new BadRequestException("Could not verify Razorpay payment link status: " + ex.getMessage());
        }
    }

    @Override
    public FetchedPaymentResult fetchPayment(String razorpayPaymentId) {
        assertCredentialsConfigured();
        try {
            RazorpayClient client = new RazorpayClient(keyId.trim(), keySecret.trim());
            return fetchPaymentWithClient(client, razorpayPaymentId);
        } catch (RazorpayException ex) {
            log.error("Failed to fetch Razorpay payment {}: {}", razorpayPaymentId, ex.getMessage());
            throw new BadRequestException("Could not verify Razorpay payment: " + ex.getMessage());
        }
    }

    private FetchedPaymentResult fetchPaymentWithClient(RazorpayClient client, String razorpayPaymentId) throws RazorpayException {
        Payment payment = client.payments.fetch(razorpayPaymentId.trim());

        String id = payment.get("id");
        String orderId = payment.has("order_id") && !payment.get("order_id").equals(JSONObject.NULL)
                ? payment.get("order_id").toString()
                : null;
        String status = payment.has("status") ? payment.get("status").toString() : "";
        long amountSubunits = payment.has("amount") && payment.get("amount") instanceof Number
                ? ((Number) payment.get("amount")).longValue() : 0L;
        String currency = payment.has("currency") && payment.get("currency") != null
                ? payment.get("currency").toString().toUpperCase(Locale.ROOT) : "INR";
        String method = payment.has("method") && payment.get("method") != null
                ? payment.get("method").toString() : "razorpay_link";
        boolean captured = payment.has("captured") && Boolean.TRUE.equals(payment.get("captured"));

        return new FetchedPaymentResult(
                id,
                orderId,
                status,
                amountSubunits,
                currency,
                method,
                captured
        );
    }

    private void assertCredentialsConfigured() {
        if (!isConfigured()) {
            throw new BadRequestException(
                    "Razorpay credentials (RAZORPAY_KEY_ID / RAZORPAY_KEY_SECRET) are not configured on the server.");
        }
    }
}
