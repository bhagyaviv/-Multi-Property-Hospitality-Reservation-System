import React, { useState, useEffect, useCallback } from 'react';
import { useAuth } from '../context/AuthContext';
import { bookingAPI } from '../services/api';
import {
  CalendarCheck,
  XCircle,
  AlertCircle,
  CheckCircle2,
  Bed,
  Clock,
  CreditCard,
  Mail,
  RefreshCw
} from 'lucide-react';

function formatCountdown(deadline, serverTime, fetchedAtMs) {
  if (!deadline) return null;
  const deadlineMs = new Date(deadline).getTime();
  const baseServerMs = serverTime ? new Date(serverTime).getTime() : fetchedAtMs;
  const initialRemainingSec = Math.max(0, Math.floor((deadlineMs - baseServerMs) / 1000));
  const elapsedSec = Math.max(0, Math.floor((Date.now() - fetchedAtMs) / 1000));
  const diffSec = Math.max(0, initialRemainingSec - elapsedSec);
  const mins = Math.floor(diffSec / 60);
  const secs = diffSec % 60;
  return {
    diffSec,
    label: `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`
  };
}

export default function MyBookings({ setActivePage }) {
  const { user } = useAuth();
  const [bookings, setBookings] = useState([]);
  const [loading, setLoading] = useState(true);
  const [actionError, setActionError] = useState('');
  const [actionSuccess, setActionSuccess] = useState('');
  const [emailBanner, setEmailBanner] = useState(null);
  const [payingId, setPayingId] = useState(null);
  const [fetchedAtMs, setFetchedAtMs] = useState(() => Date.now());
  const [, setTick] = useState(0);

  const fetchBookings = useCallback((silent = false) => {
    if (!user) return;
    if (!silent) setLoading(true);
    bookingAPI.getByUser(user.userId)
      .then((res) => {
        setBookings(res.data);
        setFetchedAtMs(Date.now());
      })
      .catch((err) => setActionError(err.customMessage || 'Failed to load bookings'))
      .finally(() => {
        if (!silent) setLoading(false);
      });
  }, [user]);

  useEffect(() => {
    fetchBookings(false);
  }, [fetchBookings]);

  // Live 1-second ticker for pending countdowns + periodic backend sync
  useEffect(() => {
    const hasPending = bookings.some((b) => b.status === 'PENDING_PAYMENT');
    if (!hasPending) return;

    const tickInterval = setInterval(() => {
      setTick((t) => t + 1);
    }, 1000);

    const syncInterval = setInterval(() => {
      fetchBookings(true);
    }, 8000);

    return () => {
      clearInterval(tickInterval);
      clearInterval(syncInterval);
    };
  }, [bookings, fetchBookings]);

  const handlePayNow = async (bookingId, simulateFailure = false) => {
    setActionError('');
    setActionSuccess('');
    setEmailBanner(null);
    setPayingId(bookingId);

    try {
      const res = await bookingAPI.pay(bookingId, {
        simulateFailure,
        paymentMethod: 'SIMULATED_CARD'
      });
      const updated = res.data;
      setActionSuccess(`Payment successful! Booking #${bookingId} is now CONFIRMED.`);
      setEmailBanner({
        bookingId: updated.bookingId,
        sent: updated.emailSent,
        status: updated.emailStatus,
        recipient: updated.emailRecipient,
        error: updated.emailError
      });
      fetchBookings(true);
    } catch (err) {
      setActionError(err.customMessage || 'Payment failed or expired.');
      fetchBookings(true);
    } finally {
      setPayingId(null);
    }
  };

  const handleCancel = async (bookingId) => {
    if (!window.confirm('Are you sure you want to cancel this reservation? Room availability will be released.')) {
      return;
    }

    setActionError('');
    setActionSuccess('');
    setEmailBanner(null);

    try {
      await bookingAPI.cancel(bookingId);
      setActionSuccess(`Booking #${bookingId} has been successfully cancelled.`);
      fetchBookings(true);
    } catch (err) {
      setActionError(err.customMessage || 'Failed to cancel booking.');
    }
  };

  if (!user) {
    return (
      <div className="card" style={{ padding: '3rem', textAlign: 'center', maxWidth: '450px', margin: '3rem auto' }}>
        <h3>Authentication Required</h3>
        <p style={{ color: 'var(--text-muted)', margin: '1rem 0' }}>Please log in to view your bookings.</p>
        <button className="btn btn-primary" onClick={() => setActivePage('login')}>Sign In</button>
      </div>
    );
  }

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem', marginBottom: '1.5rem' }}>
        <div>
          <h2 style={{ fontSize: '1.75rem', fontWeight: 700 }}>My Reservations</h2>
          <p style={{ color: 'var(--text-muted)' }}>Manage pending payments, active reservations, and confirmations</p>
        </div>
        <button className="btn btn-secondary btn-sm" onClick={() => fetchBookings(false)}>
          <RefreshCw size={14} /> Refresh Status
        </button>
      </div>

      {actionError && (
        <div className="alert alert-danger">
          <AlertCircle size={18} />
          <span>{actionError}</span>
        </div>
      )}

      {actionSuccess && (
        <div className="alert alert-success">
          <CheckCircle2 size={18} />
          <span>{actionSuccess}</span>
        </div>
      )}

      {emailBanner && (
        <div className={`alert ${emailBanner.sent ? 'alert-success' : 'alert-warning'}`} style={{ background: emailBanner.sent ? 'var(--success-bg)' : 'var(--warning-bg)', border: `1px solid ${emailBanner.sent ? '#6ee7b7' : '#fcd34d'}` }}>
          <Mail size={18} />
          <div>
            <strong>
              {emailBanner.sent
                ? `Confirmation email sent to ${emailBanner.recipient} for Booking #${emailBanner.bookingId}`
                : `Booking #${emailBanner.bookingId} confirmed — Email ${emailBanner.status || 'SKIPPED'} (${emailBanner.recipient || user.email})`}
            </strong>
            {!emailBanner.sent && emailBanner.error && (
              <div style={{ fontSize: '0.82rem', marginTop: '0.2rem' }}>{emailBanner.error}</div>
            )}
          </div>
        </div>
      )}

      {loading ? (
        <div style={{ textAlign: 'center', padding: '3rem' }}>Loading your reservations...</div>
      ) : bookings.length === 0 ? (
        <div className="card" style={{ padding: '3rem', textAlign: 'center' }}>
          <CalendarCheck size={48} style={{ color: 'var(--text-light)', margin: '0 auto 1rem' }} />
          <h3>No reservations found</h3>
          <p style={{ color: 'var(--text-muted)', margin: '0.5rem 0 1.5rem' }}>
            You haven't made any bookings yet.
          </p>
          <button className="btn btn-primary" onClick={() => setActivePage('properties')}>
            Explore Properties
          </button>
        </div>
      ) : (
        <div className="table-container">
          <table>
            <thead>
              <tr>
                <th>Booking ID</th>
                <th>Room</th>
                <th>Stay Dates</th>
                <th>Amount & Payment</th>
                <th>Status / Countdown</th>
                <th style={{ textAlign: 'right' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {bookings.map((booking) => {
                const countdown = booking.status === 'PENDING_PAYMENT'
                  ? formatCountdown(booking.paymentDeadline, booking.serverTime, fetchedAtMs)
                  : null;
                return (
                  <tr key={booking.bookingId}>
                    <td style={{ fontWeight: 700 }}>#{booking.bookingId}</td>
                    <td>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
                        <Bed size={15} style={{ color: 'var(--primary)' }} />
                        <span>Room #{booking.roomId}</span>
                      </div>
                      <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
                        Booked {new Date(booking.bookingDate).toLocaleDateString()}
                      </div>
                    </td>
                    <td>
                      <div>{booking.checkInDate} → {booking.checkOutDate}</div>
                    </td>
                    <td>
                      <div style={{ fontWeight: 700 }}>
                        {booking.totalAmount != null ? `$${booking.totalAmount.toFixed(2)}` : '—'}
                      </div>
                      <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
                        Payment: {booking.paymentStatus || 'N/A'}
                      </div>
                      {booking.status === 'CONFIRMED' && (
                        <div style={{ fontSize: '0.76rem', color: booking.emailSent ? '#065f46' : '#92400e', marginTop: '0.2rem' }}>
                          Email: {booking.emailStatus || 'N/A'}
                          {booking.emailRecipient ? ` → ${booking.emailRecipient}` : ''}
                        </div>
                      )}
                    </td>
                    <td>
                      <span
                        className={`badge ${
                          booking.status === 'CONFIRMED'
                            ? 'badge-success'
                            : booking.status === 'PENDING_PAYMENT'
                            ? 'badge-warning'
                            : 'badge-danger'
                        }`}
                      >
                        {booking.status}
                      </span>
                      {countdown && (
                        <div style={{ display: 'flex', alignItems: 'center', gap: '0.3rem', marginTop: '0.35rem', fontSize: '0.82rem', fontWeight: 700, color: countdown.diffSec <= 30 ? '#b91c1c' : '#b45309' }}>
                          <Clock size={13} />
                          <span>{countdown.diffSec > 0 ? `Expires in ${countdown.label}` : 'Expiring...'}</span>
                        </div>
                      )}
                    </td>
                    <td style={{ textAlign: 'right' }}>
                      <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem', flexWrap: 'wrap' }}>
                        {booking.status === 'PENDING_PAYMENT' && (
                          <>
                            <button
                              className="btn btn-primary btn-sm"
                              disabled={payingId === booking.bookingId || (countdown && countdown.diffSec <= 0)}
                              onClick={() => handlePayNow(booking.bookingId, false)}
                            >
                              <CreditCard size={14} />
                              {payingId === booking.bookingId ? 'Paying...' : 'Proceed to Payment'}
                            </button>
                            <button
                              className="btn btn-danger btn-sm"
                              onClick={() => handleCancel(booking.bookingId)}
                            >
                              <XCircle size={14} /> Cancel
                            </button>
                          </>
                        )}
                        {booking.status === 'CONFIRMED' && (
                          <button
                            className="btn btn-danger btn-sm"
                            onClick={() => handleCancel(booking.bookingId)}
                          >
                            <XCircle size={14} /> Cancel Booking
                          </button>
                        )}
                        {booking.status === 'EXPIRED' && (
                          <button
                            className="btn btn-secondary btn-sm"
                            onClick={() => setActivePage('rooms')}
                          >
                            <RefreshCw size={13} /> Book Again
                          </button>
                        )}
                        {booking.status === 'CANCELLED' && (
                          <span style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>Cancelled</span>
                        )}
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
