import { log } from '../log.js';
import { capitalize, isBlank } from '../util.js';

const BREVO_URL = 'https://api.brevo.com/v3/smtp/email';
const MAX_EMAIL_ATTEMPTS = 3;

const escapeHtml = (text) =>
  String(text ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');

const layout = (eyebrow, headline, bodyHtml, footerExtra = '') => `<!DOCTYPE html>
<html lang="en">
<body style="margin:0;padding:24px;background:#0B0E1A;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;">
  <div style="max-width:560px;margin:0 auto;background:#13182B;border:1px solid #2A3359;border-radius:20px;overflow:hidden;">
    <div style="height:6px;background:linear-gradient(90deg,#2C3192,#1CC5DC,#22C55E,#FBB03B,#F44D3A);"></div>
    <div style="padding:28px 28px 24px;">
      <div style="color:#1CC5DC;font-size:11px;font-weight:700;letter-spacing:1.4px;margin-bottom:8px;">${eyebrow}</div>
      <h1 style="margin:0 0 18px;color:#F8FAFC;font-size:22px;line-height:1.3;">${headline}</h1>
      ${bodyHtml}
    </div>
    <div style="padding:16px 28px;background:#0E1222;border-top:1px solid #2A3359;color:#64748B;font-size:12px;">
      OpenWord • Multi-Language Learning${footerExtra ? ` • ${footerExtra}` : ''}
    </div>
  </div>
</body>
</html>`;

function welcomeEmail({ displayName, username }) {
  const safeName = escapeHtml(displayName);
  const safeHandle = escapeHtml(username);
  return {
    subject: `Welcome to OpenWord, ${displayName}!`,
    text:
      `Welcome aboard OpenWord, ${displayName}!\n\n` +
      `Your learner profile @${username} is now active across all 10 world languages.\n` +
      `- Words, then sentences: every Level teaches a few words and uses them in full sentences.\n` +
      `- Puzzles and leagues: earn puzzle pieces and climb weekly leagues with your XP.\n` +
      `- Daily streak: complete at least 1 lesson every day to keep your flame alive.\n\n` +
      `Open the OpenWord Android app to finish onboarding and launch Level 1.`,
    html: layout(
      'WELCOME TO OPENWORD',
      `Your adventure begins, ${safeName}!`,
      `<p style="margin:0 0 16px;color:#CBD5E1;font-size:15px;line-height:1.6;">
    Welcome aboard <strong>OpenWord</strong>. Your learner profile <strong style="color:#1CC5DC;">@${safeHandle}</strong> is now active across all 10 world languages.
</p>
<div style="background:#1C2340;border:1px solid #2A3359;border-radius:14px;padding:16px;margin:18px 0;">
    <div style="color:#FBB03B;font-weight:700;font-size:13px;letter-spacing:0.6px;margin-bottom:8px;">HOW OPENWORD WORKS</div>
    <ul style="margin:0;padding-left:18px;color:#E2E8F0;font-size:14px;line-height:1.7;">
        <li><strong>Words, then sentences:</strong> every Level teaches a few words and uses them in full sentences, in 10 short lessons.</li>
        <li><strong>Puzzles and leagues:</strong> Every new lesson brings a puzzle piece, and 9 pieces make an avatar. Climb the weekly leagues with your XP.</li>
        <li><strong>Daily streak:</strong> Complete at least 1 lesson every day to keep your flame alive.</li>
    </ul>
</div>
<p style="margin:0;color:#94A3B8;font-size:13px;">
    Open the OpenWord Android app to finish onboarding and launch Level 1.
</p>`,
    ),
  };
}

function passwordResetEmail({ displayName, otpCode }) {
  const safeName = escapeHtml(displayName);
  const spacedOtp = [...otpCode].join(' ');
  return {
    subject: `${otpCode} is your OpenWord verification code`,
    text:
      `Hi ${displayName},\n\n` +
      `Your 6-digit OpenWord password reset code is: ${otpCode}\n` +
      `It expires in 15 minutes and allows up to 5 verification attempts.\n\n` +
      `If you did not request a password reset, you can safely ignore this email.`,
    html: layout(
      'SECURITY VERIFICATION',
      'Reset Your OpenWord Password',
      `<p style="margin:0 0 16px;color:#CBD5E1;font-size:15px;line-height:1.6;">
    Hi ${safeName}, enter this 6-digit verification code in the OpenWord app to reset your password:
</p>
<div style="background:#0B0E1A;border:2px solid #1CC5DC;border-radius:16px;padding:22px;text-align:center;margin:20px 0;">
    <div style="font-family:'Courier New',monospace;font-size:34px;font-weight:800;letter-spacing:8px;color:#F8FAFC;">${spacedOtp}</div>
</div>
<p style="margin:0 0 10px;color:#FBB03B;font-size:13px;font-weight:600;">
    This code expires in 15 minutes and allows up to 5 verification attempts.
</p>
<p style="margin:0;color:#94A3B8;font-size:13px;line-height:1.5;">
    If you did not request a password reset, you can safely ignore this email—your account remains secure.
</p>`,
    ),
  };
}

function securityAlertEmail({ displayName, eventTitle, eventDetail, occurredAt }) {
  const safeName = escapeHtml(displayName);
  const safeTitle = escapeHtml(eventTitle);
  const safeDetail = escapeHtml(eventDetail);
  const when = escapeHtml(occurredAt ?? new Date().toISOString());
  return {
    subject: `[OpenWord Security] ${eventTitle}`,
    text:
      `Hi ${displayName},\n\n` +
      `${eventTitle}\n${eventDetail}\nTime (UTC): ${when}\n\n` +
      `If this was not you, reset your password immediately and contact OpenWord support.`,
    html: layout(
      'SECURITY ALERT',
      safeTitle,
      `<p style="margin:0 0 14px;color:#CBD5E1;font-size:15px;line-height:1.6;">
    Hi ${safeName}, we're letting you know about a recent security change to your OpenWord account:
</p>
<div style="background:#1C2340;border:1px solid #F44D3A;border-radius:14px;padding:16px;margin:16px 0;color:#E2E8F0;font-size:14px;line-height:1.6;">
    <div>${safeDetail}</div>
    <div style="color:#94A3B8;font-size:12px;margin-top:8px;">Time (UTC): ${when}</div>
</div>
<p style="margin:0;color:#94A3B8;font-size:13px;line-height:1.5;">
    If this was you, no action is needed. If it was <strong>not</strong> you, reset your password immediately in the app and contact OpenWord support.
</p>`,
      'Transactional security notice',
    ),
  };
}

function difficultyApprovedEmail({ displayName, languageName, newDifficulty, fromChapter }) {
  const safeName = escapeHtml(displayName);
  const safeLang = escapeHtml(languageName);
  const safeDiff = escapeHtml(capitalize(newDifficulty));
  return {
    subject: `Your OpenWord ${languageName} difficulty was updated to ${safeDiff}`,
    text:
      `Great news, ${displayName}! Your request to switch ${languageName} to ${safeDiff} has been approved. ` +
      `All completed levels before Level ${fromChapter} remain preserved, and Levels ${fromChapter} onward are now ${safeDiff}.`,
    html: layout(
      'ROADMAP UPDATED',
      `Your ${safeLang} Plan Is Now ${safeDiff}`,
      `<p style="margin:0 0 16px;color:#CBD5E1;font-size:15px;line-height:1.6;">
    Great news, ${safeName}! Your request to switch <strong>${safeLang}</strong> to <strong style="color:#22C55E;">${safeDiff}</strong> has been approved.
</p>
<div style="background:#1C2340;border:1px solid #2A3359;border-radius:14px;padding:16px;margin:16px 0;color:#E2E8F0;font-size:14px;">
    All completed levels before Level ${fromChapter} remain preserved, and Levels ${fromChapter} onward are now tailored to <strong>${safeDiff}</strong>.
</div>`,
    ),
  };
}

function streakReminderEmail({ displayName, currentStreak, languageName, currentLevel, unsubscribeUrl }) {
  const safeName = escapeHtml(displayName);
  const safeLang = escapeHtml(languageName);
  const hasStreak = currentStreak > 0;
  const unsubLink = unsubscribeUrl
    ? `<a href="${escapeHtml(unsubscribeUrl)}" style="color:#94A3B8;text-decoration:underline;">Unsubscribe from reminders</a>`
    : '';
  return {
    subject: hasStreak
      ? `Keep your ${currentStreak}-day OpenWord streak alive!`
      : "Time for today's OpenWord lesson!",
    text:
      `Hey ${displayName}, you haven't completed a lesson today in ${languageName} (Level ${currentLevel}).\n` +
      `Complete just one quick 3-minute lesson before midnight to keep your streak!\n` +
      (unsubscribeUrl ? `\nUnsubscribe from reminders: ${unsubscribeUrl}` : ''),
    headers: unsubscribeUrl
      ? {
          'List-Unsubscribe': `<${unsubscribeUrl}>`,
          'List-Unsubscribe-Post': 'List-Unsubscribe=One-Click',
        }
      : undefined,
    html: layout(
      'DAILY STREAK AT RISK',
      hasStreak ? `Protect Your ${currentStreak}-Day Streak!` : 'Start a New OpenWord Streak Today!',
      `<p style="margin:0 0 16px;color:#CBD5E1;font-size:15px;line-height:1.6;">
    Hey ${safeName}, you haven't completed a lesson today in <strong>${safeLang} (Level ${currentLevel})</strong>.
</p>
<div style="background:#1C2340;border:1px solid #F44D3A;border-radius:14px;padding:16px;margin:18px 0;">
    <div style="color:#F44D3A;font-weight:700;font-size:14px;margin-bottom:6px;">DON'T RESET TO 0</div>
    <div style="color:#E2E8F0;font-size:14px;line-height:1.5;">
        Missing a full calendar day resets your OpenWord streak back to 0. Complete just one quick 3-minute lesson before midnight!
    </div>
</div>
<p style="margin:0;color:#94A3B8;font-size:13px;">
    Open the OpenWord app on your phone to jump right back into Level ${currentLevel}.
</p>`,
      unsubLink,
    ),
  };
}

function supportEmail({ senderName, senderEmail, subject, message }) {
  return {
    subject: `[OpenWord Support] ${subject}`,
    text: `Support inquiry from ${senderName} <${senderEmail}>\nSubject: ${subject}\n\n${message}`,
    html: layout(
      'OPENWORD SUPPORT MESSAGE',
      `Support Inquiry: ${escapeHtml(subject)}`,
      `<p style="margin:0 0 12px;color:#CBD5E1;font-size:14px;">
    <strong>From:</strong> ${escapeHtml(senderName)} (&lt;${escapeHtml(senderEmail)}&gt;)
</p>
<div style="background:#1C2340;border:1px solid #2A3359;border-radius:14px;padding:16px;margin:14px 0;color:#E2E8F0;font-size:14px;line-height:1.6;white-space:pre-wrap;">${escapeHtml(message)}</div>`,
    ),
  };
}

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

/** Sends through Brevo with retries/suppression checks and records each attempt in `email_logs`. Never rejects. */
export class EmailService {
  constructor(config, db) {
    this.config = config;
    this.db = db;
    this.isConfigured = !isBlank(config.brevoApiKey) && !isBlank(config.brevoSenderEmail);
  }

  sendWelcome(user, details) {
    return this.#sendToUser(user, 'welcome', welcomeEmail(details));
  }

  sendPasswordReset(user, details) {
    return this.#sendToUser(user, 'otp_reset', passwordResetEmail(details));
  }

  sendSecurityAlert(user, details, { skipLog = false } = {}) {
    return this.#sendToUser(
      user,
      'security_alert',
      securityAlertEmail({ displayName: user.displayName, ...details }),
      null,
      skipLog,
    );
  }

  sendDifficultyApproved(user, details) {
    return this.#sendToUser(user, 'difficulty_approved', difficultyApprovedEmail(details));
  }

  /** Logged under the learner's own calendar date, which is what limits reminders to one a day. */
  sendStreakReminder(user, details, localDate) {
    return this.#sendToUser(user, 'streak_reminder', streakReminderEmail(details), localDate);
  }

  async sendSupportMessage(userId, details) {
    if (!this.isConfigured || !this.config.adminEmail) {
      log.warn('Brevo or ADMIN_EMAIL is not configured; the support message was only saved.');
      return false;
    }
    const recipient = { email: this.config.adminEmail, name: 'OpenWord Admin' };
    const status = await this.#deliver(recipient, supportEmail(details));
    if (userId) await this.#record(userId, 'support_contact', status);
    return status === 'sent';
  }

  async #isSuppressed(email) {
    try {
      const row = await this.db.one('SELECT 1 FROM email_suppressions WHERE email = $1', [
        String(email).trim().toLowerCase(),
      ]);
      return Boolean(row);
    } catch {
      return false;
    }
  }

  async #sendToUser({ id, email, displayName }, type, message, localDate, skipLog = false) {
    if (!this.isConfigured) {
      if (!skipLog) await this.#record(id, type, 'skipped_unconfigured', localDate);
      return false;
    }
    if (type !== 'otp_reset' && type !== 'security_alert' && (await this.#isSuppressed(email))) {
      if (!skipLog) await this.#record(id, type, 'skipped_suppressed', localDate);
      return false;
    }
    const status = await this.#deliver({ email, name: displayName }, message);
    if (!skipLog) await this.#record(id, type, status, localDate);
    return status === 'sent';
  }

  async #deliver(recipient, { subject, html, text, headers }) {
    for (let attempt = 1; attempt <= MAX_EMAIL_ATTEMPTS; attempt += 1) {
      try {
        const response = await fetch(BREVO_URL, {
          method: 'POST',
          headers: { 'api-key': this.config.brevoApiKey, 'Content-Type': 'application/json' },
          body: JSON.stringify({
            sender: { email: this.config.brevoSenderEmail, name: this.config.brevoSenderName },
            to: [recipient],
            subject,
            htmlContent: html,
            ...(text ? { textContent: text } : {}),
            ...(headers ? { headers } : {}),
          }),
          signal: AbortSignal.timeout(20_000),
        });
        if (response.ok) return 'sent';
        const bodyPreview = (await response.text()).slice(0, 300);
        log.error(`Brevo returned ${response.status}`, { attempt, bodyPreview });
        if (response.status < 500 && response.status !== 429) {
          return `failed_${response.status}`;
        }
        if (attempt < MAX_EMAIL_ATTEMPTS) await sleep(500 * 2 ** (attempt - 1));
        else return `failed_${response.status}`;
      } catch (error) {
        log.error('Failed to reach Brevo.', error, { attempt });
        if (attempt < MAX_EMAIL_ATTEMPTS) await sleep(500 * 2 ** (attempt - 1));
        else return 'error';
      }
    }
    return 'error';
  }

  async #record(userId, type, status, localDate = null) {
    try {
      await this.db.query(
        `INSERT INTO email_logs (id, user_id, email_type, sent_date, status)
         VALUES (gen_random_uuid(), $1, $2, COALESCE($4::date, CURRENT_DATE), $3)`,
        [userId, type, status, localDate],
      );
    } catch (error) {
      log.warn(`Could not record a ${type} email: ${error.message}`);
    }
  }
}
