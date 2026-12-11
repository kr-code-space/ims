import React, { useState, useRef, useEffect } from 'react';
import {
  Sparkles,
  Send,
  RotateCcw,
  AlertCircle,
  RefreshCw,
  CheckCircle2,
  ShieldAlert,
  Loader2,
  Database,
} from 'lucide-react';
import { useAuth } from '../../auth/useAuth';
import styles from '../../styles/Assistant.module.css';

const MAX_QUESTION_LENGTH = 1000;

const EXAMPLE_PROMPTS = [
  {
    tag: 'Academic Offerings',
    text: 'Which subject offerings currently have no faculty assigned, and which classes are missing a Class Representative?',
  },
  {
    tag: 'Fee Ledger (₹)',
    text: 'Summarize our fee collection totals in ₹, including pending and overdue invoices broken down by fee type.',
  },
  {
    tag: 'Student & Faculty Counts',
    text: 'Give a department-wise breakdown of active and archived students and faculty, plus how many active profiles lack a portal login.',
  },
  {
    tag: 'Readiness Briefing',
    text: 'Summarize key administrative gaps right now across unallocated courses, overdue fees, and LAB_ACCESS staffing.',
  },
];

function mapAssistantError(err) {
  const status = err?.response?.status;
  if (status === 503) {
    return 'Your Assistant is currently unavailable because the server AI integration is not configured yet.';
  }
  if (status === 401 || status === 403) {
    return 'You do not have permission to access Your Assistant. Please sign in with an Admin account.';
  }
  if (status === 429) {
    return 'The AI service is receiving too many requests right now. Please wait a moment and try again.';
  }
  if (status === 504) {
    return 'Your Assistant took too long to respond. Please retry your question.';
  }
  if (status === 400) {
    return err?.response?.data?.message || 'Please enter a valid question (up to 1000 characters).';
  }
  if (status === 502) {
    const serverMsg =
      err?.response?.data?.error === 'Bad Gateway' && typeof err?.response?.data?.message === 'string'
        ? err.response.data.message.trim()
        : '';
    return serverMsg || 'Your Assistant could not get a valid response from the AI service. Please try again.';
  }
  return 'Unable to reach Your Assistant right now. Please check your connection and try again.';
}

function renderFormattedLines(text) {
  const blocks = [];
  const lines = String(text || '').split(/\r?\n/);
  let listItems = [];

  const flushList = (keyPrefix) => {
    if (listItems.length > 0) {
      blocks.push(
        <ul key={`${keyPrefix}-ul`}>
          {listItems.map((item, idx) => (
            <li key={`${keyPrefix}-li-${idx}`}>{item}</li>
          ))}
        </ul>
      );
      listItems = [];
    }
  };

  lines.forEach((rawLine, index) => {
    const line = rawLine.trim();
    if (!line) {
      flushList(`blk-${index}`);
      return;
    }
    const bulletMatch = line.match(/^[-*•]\s+(.*)$/);
    if (bulletMatch) {
      listItems.push(bulletMatch[1]);
    } else {
      flushList(`blk-${index}`);
      blocks.push(<p key={`p-${index}`}>{line}</p>);
    }
  });

  flushList('end');
  return blocks;
}

export default function AdminAssistant({ apiClient: propClient }) {
  const { apiClient: authClient } = useAuth();
  const apiClient = propClient || authClient;

  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [isSending, setIsSending] = useState(false);
  const [failedRequest, setFailedRequest] = useState(null);

  const threadEndRef = useRef(null);
  const textareaRef = useRef(null);

  useEffect(() => {
    threadEndRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' });
  }, [messages, isSending, failedRequest]);

  const sendQuestion = async (rawQuestion, { appendUserMessage = true } = {}) => {
    const question = rawQuestion.trim();
    if (!question || isSending) return;
    if (question.length > MAX_QUESTION_LENGTH) {
      setFailedRequest({
        question,
        message: `Questions must not exceed ${MAX_QUESTION_LENGTH} characters.`,
      });
      return;
    }

    setFailedRequest(null);
    if (appendUserMessage) {
      setMessages((prev) => [
        ...prev,
        { id: `u-${Date.now()}-${prev.length}`, role: 'user', text: question },
      ]);
      setInput('');
    }

    setIsSending(true);
    try {
      const res = await apiClient.post('/admin/ai/ask', { question });
      const data = res?.data || {};
      setMessages((prev) => [
        ...prev,
        {
          id: `a-${Date.now()}-${prev.length}`,
          role: 'assistant',
          text: data.answer || 'No response returned.',
          dataSources: Array.isArray(data.dataSources) ? data.dataSources : [],
        },
      ]);
    } catch (err) {
      setFailedRequest({
        question,
        message: mapAssistantError(err),
      });
    } finally {
      setIsSending(false);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    sendQuestion(input);
  };

  const handleKeyDown = (e) => {
    if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault();
      sendQuestion(input);
    }
  };

  const handleNewConversation = () => {
    if (isSending) return;
    setMessages([]);
    setFailedRequest(null);
    setInput('');
    textareaRef.current?.focus();
  };

  return (
    <div className={styles.workspace}>
      <div className={styles.headerBar}>
        <div className={styles.headerText}>
          <p className={styles.eyebrow}>Admin Operations Assistant</p>
          <h1 className={styles.title}>Your Assistant</h1>
          <p className={styles.subtitle}>
            Ask read-only operational questions grounded in live IMS Academic Structure, Student &amp; Faculty
            summaries, Fee Ledger totals (₹), and User Role counts.
          </p>
        </div>

        <div className={styles.headerActions}>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={handleNewConversation}
            disabled={isSending || (messages.length === 0 && !failedRequest && !input)}
          >
            <RotateCcw size={15} />
            <span>New Conversation</span>
          </button>
        </div>
      </div>

      <section className={styles.shell} aria-label="Your Assistant workspace">
        <div className={styles.scopeBar}>
          <span className={styles.scopeSummary}>
            <Database size={14} style={{ color: 'var(--primary)' }} />
            <span>
              <strong>Connected:</strong> Academic Structure, Student &amp; Faculty counts, Fee Ledger (₹), User Role counts
            </span>
          </span>
          <span className={styles.scopeNotice}>
            In-session only (conversations are not stored)
          </span>
        </div>

        <div className={styles.messagesArea} role="log" aria-live="polite" aria-label="Assistant messages">
          {messages.length === 0 && !failedRequest && !isSending ? (
            <div className={styles.emptyState}>
              <div className={styles.emptyHero}>
                <div className={styles.emptyBadge}>
                  <Sparkles size={22} />
                </div>
                <h2 className={styles.emptyTitle}>Institutional Operations &amp; Readiness Briefing</h2>
                <p className={styles.emptyDesc}>
                  Your Assistant reads sanitized, aggregated summaries from authorized Admin services on each question.
                  Personal identities and write actions are intentionally excluded.
                </p>
              </div>

              <div className={styles.scopeGrid}>
                <div className={styles.scopeCard}>
                  <div className={styles.scopeCardTitle}>
                    <CheckCircle2 size={15} style={{ color: 'var(--success)' }} />
                    <span>Can answer</span>
                  </div>
                  <ul className={styles.scopeList}>
                    <li>Active/archived student &amp; faculty counts by department and missing portal logins</li>
                    <li>Unallocated subject offerings, classes missing CRs, active terms &amp; enrolments</li>
                    <li>Fee billed, collected, outstanding &amp; overdue invoice totals in ₹ by fee head</li>
                    <li>Portal account counts by role and faculty <code>LAB_ACCESS</code> totals</li>
                  </ul>
                </div>

                <div className={styles.scopeCard}>
                  <div className={styles.scopeCardTitle}>
                    <ShieldAlert size={15} style={{ color: 'var(--warning)' }} />
                    <span>Cannot access or perform</span>
                  </div>
                  <ul className={styles.scopeList}>
                    <li>Individual student/faculty emails, usernames, roll numbers, or passwords</li>
                    <li>Individual attendance logs, assignment submissions, or marks/grades</li>
                    <li>Library books/loans, campus facilities/staff logs, doubt forum, or audit entries</li>
                    <li>Creating, editing, archiving, or deleting records in IMS</li>
                  </ul>
                </div>
              </div>

              <div className={styles.promptsSection}>
                <div className={styles.promptsLabel}>Try an operational question</div>
                <div className={styles.promptsGrid}>
                  {EXAMPLE_PROMPTS.map((item) => (
                    <button
                      key={item.tag}
                      type="button"
                      className={styles.promptCard}
                      onClick={() => sendQuestion(item.text)}
                      disabled={isSending}
                    >
                      <span className={styles.promptTag}>{item.tag}</span>
                      <span className={styles.promptText}>{item.text}</span>
                    </button>
                  ))}
                </div>
              </div>
            </div>
          ) : (
            <>
              {messages.map((msg) =>
                msg.role === 'user' ? (
                  <div key={msg.id} className={styles.messageRowUser}>
                    <div className={styles.userBubble}>{msg.text}</div>
                  </div>
                ) : (
                  <div key={msg.id} className={styles.messageRowAssistant}>
                    <div className={styles.assistantAvatar} aria-hidden="true">
                      <Sparkles size={16} />
                    </div>
                    <div className={styles.assistantCard}>
                      <div className={styles.assistantHeader}>
                        <span className={styles.assistantName}>Your Assistant</span>
                      </div>
                      <div className={styles.assistantBody}>{renderFormattedLines(msg.text)}</div>
                      {msg.dataSources?.length > 0 && (
                        <div className={styles.sourcesRow}>
                          <span className={styles.sourcesLabel}>Context:</span>
                          {msg.dataSources.map((src) => (
                            <span key={src} className={styles.sourceChip}>
                              {src}
                            </span>
                          ))}
                        </div>
                      )}
                    </div>
                  </div>
                )
              )}

              {isSending && (
                <div className={styles.messageRowAssistant}>
                  <div className={styles.assistantAvatar} aria-hidden="true">
                    <Sparkles size={16} />
                  </div>
                  <div className={styles.loadingCard}>
                    <Loader2 size={16} style={{ animation: 'spin 0.8s linear infinite' }} />
                    <span>Reviewing current institutional summaries...</span>
                  </div>
                </div>
              )}

              {failedRequest && (
                <div className={styles.errorBanner} role="alert">
                  <div className={styles.errorInfo}>
                    <AlertCircle size={18} style={{ color: 'var(--danger)', flexShrink: 0 }} />
                    <span>{failedRequest.message}</span>
                  </div>
                  <button
                    type="button"
                    className="btn btn-secondary"
                    style={{ padding: '6px 12px', fontSize: '0.82rem' }}
                    onClick={() => sendQuestion(failedRequest.question, { appendUserMessage: false })}
                    disabled={isSending}
                  >
                    <RefreshCw size={14} />
                    <span>Retry</span>
                  </button>
                </div>
              )}
            </>
          )}
          <div ref={threadEndRef} />
        </div>

        <form onSubmit={handleSubmit} className={styles.composer}>
          <div className={styles.composerRow}>
            <textarea
              ref={textareaRef}
              className={styles.textarea}
              placeholder="Ask about unallocated offerings, overdue fees, department staffing, or missing portal logins..."
              aria-label="Ask Your Assistant"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              onKeyDown={handleKeyDown}
              maxLength={MAX_QUESTION_LENGTH}
              rows={2}
              disabled={isSending}
            />
            <button
              type="submit"
              className={`btn btn-primary ${styles.sendBtn}`}
              disabled={isSending || !input.trim()}
            >
              {isSending ? (
                <Loader2 size={17} style={{ animation: 'spin 0.8s linear infinite' }} />
              ) : (
                <Send size={17} />
              )}
              <span>{isSending ? 'Sending' : 'Send'}</span>
            </button>
          </div>
          <div className={styles.composerMeta}>
            <span>Press Enter to send • Shift+Enter for a new line</span>
            <span>
              {input.length} / {MAX_QUESTION_LENGTH}
            </span>
          </div>
        </form>
      </section>
    </div>
  );
}
