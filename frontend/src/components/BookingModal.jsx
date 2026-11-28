import React, { useState, useEffect } from 'react';
import { useAuth } from '../context/AuthContext';
import { bookingAPI } from '../services/api';
import {
  AlertCircle,
  CheckCircle2,
  ArrowLeft,
  ShieldAlert,
  Clock,
  CreditCard,
  Mail,
  RefreshCw,
  XCircle
} from 'lucide-react';

function formatRemaining(seconds) {
  if (seconds <= 0) return '00:00';
  const mins = Math.floor(seconds / 60);
  const secs = seconds % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}

export default function BookingModal({ room, initialCheckIn = '', initialCheckOut = '', setActivePage }) {
  const { user } = useAuth();
  const today = new Date().toISOString().split('T')[0];

  const [checkIn, setCheckIn] = useState(initialCheckIn);
  const [checkOut, setCheckOut] = useState(initialCheckOut);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  // Stage: 'form' | 'payment' | 'confirmed' | 'expired'
  const [stage, setStage] = useState('form');
  const [activeBooking, setActiveBooking] = useState(null);
  const [secondsLeft, setSecondsLeft] = useState(0);
  const [paying, setPaying] = useState(false);
  const [paymentError, setPaymentError] = useState('');

  useEffect(() => {
    if (stage !== 'payment' || !activeBooking?.paymentDeadline) return;

    const deadlineMs = new Date(activeBooking.paymentDeadline).getTime();
    const serverNowMs = activeBooking.serverTime
      ? new Date(activeBooking.serverTime).getTime()
      : Date.now();
    const initialRemaining = Math.max(0, Math.floor((deadlineMs - serverNowMs) / 1000));
    const targetEndMs = Date.now() + initialRemaining * 1000;

    const computeRemaining = () => Math.max(0, Math.floor((targetEndMs - Date.now()) / 1000));

    setSecondsLeft(computeRemaining());

    const timer = setInterval(() => {
      const rem = computeRemaining();
      setSecondsLeft(rem);
      if (rem <= 0) {
        clearInterval(timer);
        // Sync with backend to confirm backend expiry & room release
        bookingAPI.getById(activeBooking.bookingId)
          .then((res) => setActiveBooking(res.data))
          .catch(() => {});
        setStage('expired');
      }
    }, 1000);

    return () => clearInterval(timer);
  }, [stage, activeBooking?.bookingId, activeBooking?.paymentDeadline]);

  if (!room) {
    return (
      <div className="card" style={{ padding: '2rem', textAlign: 'center' }}>
        <h3>No room selected</h3>
        <button className="btn btn-secondary" onClick={() => setActivePage('rooms')}>
          Back to Rooms
        </button>
      </div>
    );
  }

  if (!user) {
    return (
      <div className="card" style={{ maxWidth: '450px', margin: '3rem auto', padding: '2rem', textAlign: 'center' }}>
        <ShieldAlert size={48} style={{ color: 'var(--accent)', margin: '0 auto 1rem' }} />
        <h2>Authentication Required</h2>
        <p style={{ color: 'var(--text-muted)', margin: '1rem 0' }}>
          Please log in or create an account to book room #{room.roomNumber}.
        </p>
        <button className="btn btn-primary" onClick={() => setActivePage('login')} style={{ width: '100%' }}>
          Sign In to Continue
        </button>
      </div>
    );
  }

  let nights = 0;
  let totalCost = 0;
  if (checkIn && checkOut) {
    const start = new Date(checkIn);
    const end = new Date(checkOut);
    const diffTime = end - start;
    if (diffTime > 0) {
      nights = Math.ceil(diffTime / (1000 * 60 * 60 * 24));
      totalCost = nights * room.price;
    }
  }

  const handleBooking = async (e) => {
    e.preventDefault();
    setError('');
    setPaymentError('');

    if (nights <= 0) {
      setError('Check-out date must be after check-in date');
      return;
    }

    setLoading(true);
    try {
      const payload = {
        userId: user.userId,
        roomId: room.roomId,
        checkInDate: checkIn,
        checkOutDate: checkOut
      };

      const response = await bookingAPI.create(payload);
      setActiveBooking(response.data);
      setStage('payment');
    } catch (err) {
      setError(err.customMessage || 'Reservation failed. Please check date availability.');
    } finally {
      setLoading(false);
    }
  };

  const handlePayment = async (simulateFailure = false) => {
    if (!activeBooking) return;
    setPaying(true);
    setPaymentError('');

    try {
      const response = await bookingAPI.pay(activeBooking.bookingId, {
        simulateFailure,
        paymentMethod: 'SIMULATED_CARD'
      });
      setActiveBooking(response.data);
      setStage('confirmed');
    } catch (err) {
      const status = err.response?.status;
      const msg = err.customMessage || err.response?.data?.message || 'Payment could not be completed.';
      if (status === 410) {
        setStage('expired');
        setPaymentError(msg);
      } else {
        setPaymentError(msg);
        // Refresh booking so FAILED paymentStatus is reflected
        bookingAPI.getById(activeBooking.bookingId)
          .then((res) => setActiveBooking(res.data))
          .catch(() => {});
      }
    } finally {
      setPaying(false);
    }
  };

  const handleCancelPending = async () => {
    if (!activeBooking) return;
    setPaying(true);
    try {
      await bookingAPI.cancel(activeBooking.bookingId);
      setActivePage('my-bookings');
    } catch (err) {
      setPaymentError(err.customMessage || 'Could not cancel reservation.');
    } finally {
      setPaying(false);
    }
  };

  const handleResetToForm = () => {
    setActiveBooking(null);
    setError('');
    setPaymentError('');
    setStage('form');
  };

  return (
    <div style={{ maxWidth: '560px', margin: '2rem auto' }}>
      <button
        className="btn btn-secondary btn-sm"
        onClick={() => setActivePage('rooms')}
        style={{ marginBottom: '1.25rem' }}
      >
        <ArrowLeft size={16} /> Choose Another Room
      </button>

      <div className="card" style={{ padding: '2rem' }}>
        <div style={{ borderBottom: '1px solid var(--border)', paddingBottom: '1rem', marginBottom: '1.5rem' }}>
          <span className="badge badge-primary" style={{ marginBottom: '0.5rem' }}>
            {stage === 'form' && 'Step 1: Reservation'}
            {stage === 'payment' && 'Step 2: Payment Countdown'}
            {stage === 'confirmed' && 'Step 3: Confirmed'}
            {stage === 'expired' && 'Reservation Expired'}
          </span>
          <h2 style={{ fontSize: '1.5rem', fontWeight: 700 }}>Book Room #{room.roomNumber}</h2>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.75rem', color: 'var(--text-muted)', fontSize: '0.9rem', marginTop: '0.35rem' }}>
            <span>{room.roomType}</span>
            <span>•</span>
            <span>Capacity: {room.capacity} Guests</span>
            <span>•</span>
            <span style={{ fontWeight: 700, color: 'var(--primary)' }}>${room.price}/night</span>
          </div>
        </div>

        {/* STAGE 1: RESERVATION FORM */}
        {stage === 'form' && (
          <>
            {error && (
              <div className="alert alert-danger" style={{ borderLeft: '4px solid #b91c1c' }}>
                <AlertCircle size={20} />
                <div>
                  <div style={{ fontWeight: 700 }}>Reservation Failed</div>
                  <div>{error}</div>
                </div>
              </div>
            )}

            <form onSubmit={handleBooking} style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
              <div>
                <label style={{ display: 'block', fontSize: '0.85rem', fontWeight: 600, marginBottom: '0.35rem' }}>
                  Check-In Date
                </label>
                <input
                  type="date"
                  required
                  min={today}
                  value={checkIn}
                  onChange={(e) => setCheckIn(e.target.value)}
                />
              </div>

              <div>
                <label style={{ display: 'block', fontSize: '0.85rem', fontWeight: 600, marginBottom: '0.35rem' }}>
                  Check-Out Date
                </label>
                <input
                  type="date"
                  required
                  min={checkIn || today}
                  value={checkOut}
                  onChange={(e) => setCheckOut(e.target.value)}
                />
              </div>

              {nights > 0 && (
                <div style={{ background: '#f8fafc', border: '1px solid var(--border)', borderRadius: 'var(--radius-sm)', padding: '1rem' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '0.5rem', fontSize: '0.9rem' }}>
                    <span>Duration</span>
                    <span style={{ fontWeight: 600 }}>{nights} Night(s)</span>
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '0.5rem', fontSize: '0.9rem' }}>
                    <span>Rate per Night</span>
                    <span>${room.price}</span>
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', borderTop: '1px solid var(--border)', paddingTop: '0.5rem', fontWeight: 700, fontSize: '1.1rem' }}>
                    <span>Total Amount</span>
                    <span style={{ color: 'var(--primary)' }}>${totalCost.toFixed(2)}</span>
                  </div>
                </div>
              )}

              <button
                type="submit"
                className="btn btn-primary"
                disabled={loading || nights <= 0}
                style={{ padding: '0.85rem', fontSize: '1rem', marginTop: '0.5rem' }}
              >
                {loading ? 'Reserving Room Hold...' : 'Reserve & Proceed to Payment'}
              </button>
            </form>
          </>
        )}

        {/* STAGE 2: PAYMENT COUNTDOWN */}
        {stage === 'payment' && activeBooking && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
            <div
              style={{
                background: secondsLeft <= 30 ? 'var(--danger-bg)' : 'var(--warning-bg)',
                border: `1px solid ${secondsLeft <= 30 ? '#fca5a5' : '#fcd34d'}`,
                borderRadius: 'var(--radius-md)',
                padding: '1.25rem',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                gap: '1rem',
                flexWrap: 'wrap'
              }}
            >
              <div>
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', fontWeight: 700, color: secondsLeft <= 30 ? '#b91c1c' : '#92400e' }}>
                  <Clock size={18} />
                  <span>Complete Payment Before Deadline</span>
                </div>
                <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', marginTop: '0.25rem' }}>
                  Deadline: {new Date(activeBooking.paymentDeadline).toLocaleTimeString()}
                </div>
              </div>
              <div
                data-testid="payment-countdown"
                style={{
                  fontSize: '1.75rem',
                  fontWeight: 800,
                  fontVariantNumeric: 'tabular-nums',
                  color: secondsLeft <= 30 ? '#b91c1c' : '#b45309'
                }}
              >
                {formatRemaining(secondsLeft)}
              </div>
            </div>

            <div style={{ background: '#f8fafc', border: '1px solid var(--border)', borderRadius: 'var(--radius-sm)', padding: '1rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '0.5rem', fontSize: '0.9rem' }}>
                <span style={{ color: 'var(--text-muted)' }}>Booking ID</span>
                <span style={{ fontWeight: 700 }}>#{activeBooking.bookingId}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '0.5rem', fontSize: '0.9rem' }}>
                <span style={{ color: 'var(--text-muted)' }}>Booking Status</span>
                <span className="badge badge-warning">PENDING_PAYMENT</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '0.5rem', fontSize: '0.9rem' }}>
                <span style={{ color: 'var(--text-muted)' }}>Stay Dates</span>
                <span>{activeBooking.checkInDate} → {activeBooking.checkOutDate}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', borderTop: '1px solid var(--border)', paddingTop: '0.5rem', fontWeight: 700, fontSize: '1.1rem' }}>
                <span>Amount Due</span>
                <span style={{ color: 'var(--primary)' }}>${(activeBooking.totalAmount ?? totalCost).toFixed(2)}</span>
              </div>
            </div>

            <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)', background: '#eff6ff', border: '1px solid #bfdbfe', padding: '0.65rem 0.85rem', borderRadius: 'var(--radius-sm)' }}>
              <strong>Simulated Payment Workflow (Demo):</strong> Room #{room.roomNumber} is temporarily held for you until the countdown expires. No real card charge is performed.
            </div>

            {paymentError && (
              <div className="alert alert-danger" style={{ borderLeft: '4px solid #b91c1c' }}>
                <AlertCircle size={18} />
                <div>
                  <div style={{ fontWeight: 700 }}>Payment Failed</div>
                  <div>{paymentError}</div>
                </div>
              </div>
            )}

            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
              <button
                type="button"
                className="btn btn-primary"
                disabled={paying || secondsLeft <= 0}
                onClick={() => handlePayment(false)}
                style={{ padding: '0.85rem', fontSize: '1rem' }}
              >
                <CreditCard size={18} />
                {paying ? 'Processing Simulated Payment...' : paymentError ? 'Retry & Proceed to Payment' : 'Proceed to Payment'}
              </button>

              <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  disabled={paying || secondsLeft <= 0}
                  onClick={() => handlePayment(true)}
                  style={{ flex: 1 }}
                >
                  Simulate Payment Failure
                </button>
                <button
                  type="button"
                  className="btn btn-danger btn-sm"
                  disabled={paying}
                  onClick={handleCancelPending}
                  style={{ flex: 1 }}
                >
                  <XCircle size={14} /> Cancel Hold
                </button>
              </div>
            </div>
          </div>
        )}

        {/* STAGE 3: CONFIRMED & EMAIL STATUS */}
        {stage === 'confirmed' && activeBooking && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
            <div className="alert alert-success" style={{ marginBottom: 0 }}>
              <CheckCircle2 size={22} />
              <div>
                <div style={{ fontWeight: 700, fontSize: '1.05rem' }}>Booking Confirmed!</div>
                <div>Reservation #{activeBooking.bookingId} is paid and confirmed.</div>
              </div>
            </div>

            <div style={{ background: '#f8fafc', border: '1px solid var(--border)', borderRadius: 'var(--radius-sm)', padding: '1rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '0.5rem', fontSize: '0.9rem' }}>
                <span style={{ color: 'var(--text-muted)' }}>Booking ID</span>
                <span style={{ fontWeight: 700 }}>#{activeBooking.bookingId}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '0.5rem', fontSize: '0.9rem' }}>
                <span style={{ color: 'var(--text-muted)' }}>Booking Status</span>
                <span className="badge badge-success">{activeBooking.status}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '0.5rem', fontSize: '0.9rem' }}>
                <span style={{ color: 'var(--text-muted)' }}>Payment Status</span>
                <span className="badge badge-success">{activeBooking.paymentStatus} (Simulated)</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.9rem' }}>
                <span style={{ color: 'var(--text-muted)' }}>Amount Paid</span>
                <span style={{ fontWeight: 700, color: 'var(--primary)' }}>${(activeBooking.totalAmount ?? 0).toFixed(2)}</span>
              </div>
            </div>

            {/* Email Confirmation Status */}
            <div
              style={{
                background: activeBooking.emailSent ? 'var(--success-bg)' : 'var(--warning-bg)',
                border: `1px solid ${activeBooking.emailSent ? '#6ee7b7' : '#fcd34d'}`,
                borderRadius: 'var(--radius-sm)',
                padding: '1rem'
              }}
            >
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', fontWeight: 700, marginBottom: '0.35rem', color: activeBooking.emailSent ? '#065f46' : '#92400e' }}>
                <Mail size={18} />
                <span>
                  {activeBooking.emailSent
                    ? 'Confirmation Email Sent'
                    : `Email Delivery ${activeBooking.emailStatus || 'Unavailable'}`}
                </span>
              </div>
              <div style={{ fontSize: '0.85rem', color: 'var(--text-main)' }}>
                <div><strong>Recipient:</strong> {activeBooking.emailRecipient || user.email}</div>
                <div><strong>Booking ID:</strong> #{activeBooking.bookingId}</div>
                {!activeBooking.emailSent && (
                  <div style={{ marginTop: '0.35rem', color: '#92400e' }}>
                    {activeBooking.emailError || 'SMTP email delivery failed or is not configured. Your booking remains CONFIRMED and an in-app notification was created.'}
                  </div>
                )}
              </div>
            </div>

            <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
              <button className="btn btn-primary" onClick={() => setActivePage('my-bookings')} style={{ flex: 1 }}>
                View My Bookings
              </button>
              <button className="btn btn-secondary" onClick={() => setActivePage('notifications')} style={{ flex: 1 }}>
                View Notifications
              </button>
            </div>
            <button className="btn btn-secondary btn-sm" onClick={handleResetToForm}>
              <RefreshCw size={14} /> Book Another Date
            </button>
          </div>
        )}

        {/* EXPIRED STATE */}
        {stage === 'expired' && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
            <div className="alert alert-danger" style={{ borderLeft: '4px solid #b91c1c', marginBottom: 0 }}>
              <Clock size={22} />
              <div>
                <div style={{ fontWeight: 700 }}>Payment Deadline Expired</div>
                <div>
                  Reservation #{activeBooking?.bookingId} expired because payment was not completed before the deadline. Room availability has been automatically released.
                </div>
              </div>
            </div>

            <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
              <button className="btn btn-primary" onClick={handleResetToForm} style={{ flex: 1 }}>
                <RefreshCw size={16} /> Create Another Booking
              </button>
              <button className="btn btn-secondary" onClick={() => setActivePage('my-bookings')} style={{ flex: 1 }}>
                View My Bookings
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
