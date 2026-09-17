import React, { useState, useEffect } from 'react';
import { useAuth } from '../context/AuthContext';
import { bookingAPI } from '../services/api';
import { CalendarCheck, XCircle, AlertCircle, CheckCircle2, Bed } from 'lucide-react';

export default function MyBookings({ setActivePage }) {
  const { user } = useAuth();
  const [bookings, setBookings] = useState([]);
  const [loading, setLoading] = useState(true);
  const [actionError, setActionError] = useState('');
  const [actionSuccess, setActionSuccess] = useState('');

  const fetchBookings = () => {
    if (!user) return;
    setLoading(true);
    bookingAPI.getByUser(user.userId)
      .then((res) => setBookings(res.data))
      .catch((err) => setActionError(err.customMessage || 'Failed to load bookings'))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    fetchBookings();
  }, [user]);

  const handleCancel = async (bookingId) => {
    if (!window.confirm('Are you sure you want to cancel this reservation? Room availability will be released.')) {
      return;
    }

    setActionError('');
    setActionSuccess('');

    try {
      await bookingAPI.cancel(bookingId);
      setActionSuccess(`Booking #${bookingId} has been successfully cancelled.`);
      fetchBookings();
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
      <div style={{ marginBottom: '1.5rem' }}>
        <h2 style={{ fontSize: '1.75rem', fontWeight: 700 }}>My Reservations</h2>
        <p style={{ color: 'var(--text-muted)' }}>Manage your active and past room reservations</p>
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
                <th>Room ID</th>
                <th>Check-In</th>
                <th>Check-Out</th>
                <th>Booked On</th>
                <th>Status</th>
                <th style={{ textAlign: 'right' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {bookings.map((booking) => (
                <tr key={booking.bookingId}>
                  <td style={{ fontWeight: 700 }}>#{booking.bookingId}</td>
                  <td>
                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
                      <Bed size={15} style={{ color: 'var(--primary)' }} />
                      <span>Room #{booking.roomId}</span>
                    </div>
                  </td>
                  <td>{booking.checkInDate}</td>
                  <td>{booking.checkOutDate}</td>
                  <td style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>
                    {new Date(booking.bookingDate).toLocaleDateString()}
                  </td>
                  <td>
                    <span className={`badge ${
                      booking.status === 'CONFIRMED'
                        ? 'badge-success'
                        : booking.status === 'CANCELLED'
                        ? 'badge-danger'
                        : 'badge-warning'
                    }`}>
                      {booking.status}
                    </span>
                  </td>
                  <td style={{ textAlign: 'right' }}>
                    {booking.status === 'CONFIRMED' ? (
                      <button
                        className="btn btn-danger btn-sm"
                        onClick={() => handleCancel(booking.bookingId)}
                      >
                        <XCircle size={14} /> Cancel Booking
                      </button>
                    ) : (
                      <span style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>Completed</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
