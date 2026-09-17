import React, { useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { bookingAPI } from '../services/api';
import { Calendar, AlertCircle, CheckCircle2, Bed, ArrowLeft, ShieldAlert } from 'lucide-react';

export default function BookingModal({ room, setActivePage }) {
  const { user } = useAuth();
  const today = new Date().toISOString().split('T')[0];

  const [checkIn, setCheckIn] = useState('');
  const [checkOut, setCheckOut] = useState('');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [loading, setLoading] = useState(false);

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

  // Calculate nights and total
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
    setSuccess('');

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
      setSuccess(`Booking Confirmed! Reservation ID #${response.data.bookingId}`);
      setTimeout(() => {
        setActivePage('my-bookings');
      }, 1600);
    } catch (err) {
      // Handles 409 Conflict with "Room is already booked for the selected dates."
      setError(err.customMessage || 'Reservation failed. Please check date availability.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ maxWidth: '520px', margin: '2rem auto' }}>
      <button
        className="btn btn-secondary btn-sm"
        onClick={() => setActivePage('rooms')}
        style={{ marginBottom: '1.25rem' }}
      >
        <ArrowLeft size={16} /> Choose Another Room
      </button>

      <div className="card" style={{ padding: '2rem' }}>
        <div style={{ borderBottom: '1px solid var(--border)', paddingBottom: '1rem', marginBottom: '1.5rem' }}>
          <span className="badge badge-primary" style={{ marginBottom: '0.5rem' }}>Reservation Form</span>
          <h2 style={{ fontSize: '1.5rem', fontWeight: 700 }}>Book Room #{room.roomNumber}</h2>
          <div style={{ display: 'flex', gap: '1rem', color: 'var(--text-muted)', fontSize: '0.9rem', marginTop: '0.35rem' }}>
            <span>{room.roomType}</span>
            <span>•</span>
            <span>Capacity: {room.capacity} Guests</span>
            <span>•</span>
            <span style={{ fontWeight: 700, color: 'var(--primary)' }}>${room.price}/night</span>
          </div>
        </div>

        {error && (
          <div className="alert alert-danger" style={{ borderLeft: '4px solid #b91c1c' }}>
            <AlertCircle size={20} />
            <div>
              <div style={{ fontWeight: 700 }}>Reservation Failed</div>
              <div>{error}</div>
            </div>
          </div>
        )}

        {success && (
          <div className="alert alert-success">
            <CheckCircle2 size={20} />
            <div>{success}</div>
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
            {loading ? 'Validating Availability...' : 'Confirm & Complete Reservation'}
          </button>
        </form>
      </div>
    </div>
  );
}
