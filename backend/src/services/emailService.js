const DEFAULT_BREVO_API_BASE_URL = 'https://api.brevo.com/v3';
const EMAIL_TIMEOUT_MS = 10 * 1000;

/**
 * Sends one transactional email through Brevo.
 * Never throws: every failure is a controlled result so reminder loops keep going.
 */
async function sendEmail({ to, subject, textContent, htmlContent }) {
  const recipient = typeof to === 'string' ? to.trim() : '';
  const emailSubject = typeof subject === 'string' ? subject.trim() : '';

  if (!recipient || !emailSubject) {
    return { ok: false, statusCode: 400, error: 'Recipient and subject are required.' };
  }

  const apiKey = process.env.BREVO_API_KEY || '';
  const senderEmail = process.env.BREVO_SENDER_EMAIL || '';
  const senderName = process.env.BREVO_SENDER_NAME || 'InternLog';
  const baseUrl = (process.env.BREVO_API_BASE_URL || DEFAULT_BREVO_API_BASE_URL).replace(
    /\/+$/,
    ''
  );

  if (!apiKey || !senderEmail) {
    return { ok: false, statusCode: 503, error: 'Email notifications are not configured.' };
  }

  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), EMAIL_TIMEOUT_MS);

  try {
    const response = await fetch(`${baseUrl}/smtp/email`, {
      method: 'POST',
      headers: {
        'api-key': apiKey,
        'Content-Type': 'application/json',
        Accept: 'application/json'
      },
      body: JSON.stringify({
        sender: { name: senderName, email: senderEmail },
        to: [{ email: recipient }],
        subject: emailSubject,
        textContent: textContent || '',
        htmlContent: htmlContent || ''
      }),
      signal: controller.signal
    });

    if (!response.ok) {
      const body = await response.text().catch(() => '');
      console.error('[emailService] Brevo error', response.status, body.slice(0, 500));
      return {
        ok: false,
        statusCode: 502,
        error: 'The email provider rejected the message.'
      };
    }

    const data = await response.json().catch(() => ({}));
    const messageId = data?.messageId || null;
    console.log('[emailService] Email accepted', response.status, messageId || 'no-message-id');

    return { ok: true, statusCode: response.status, messageId };
  } catch (error) {
    if (error.name === 'AbortError') {
      return { ok: false, statusCode: 504, error: 'The email provider timed out.' };
    }

    console.error('[emailService] Network error', error.message);
    return { ok: false, statusCode: 502, error: 'Unable to reach the email provider.' };
  } finally {
    clearTimeout(timeout);
  }
}

module.exports = { sendEmail };
