import React, { useState, useEffect } from 'react';
import { useAuth } from '../context/AuthContext';
import { notificationAPI } from '../services/api';
import { Bell, CheckCircle2, CalendarX, Check, AlertCircle } from 'lucide-react';

export default function Notifications({ setActivePage }) {
  const { user } = useAuth();
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);

  const fetchNotifications = () => {
    if (!user) return;
    setLoading(true);
    notificationAPI.getByUser(user.userId)
      .then((res) => setNotifications(res.data))
      .catch((err) => console.error(err))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    fetchNotifications();
  }, [user]);

  const handleMarkAsRead = async (id) => {
    try {
      await notificationAPI.markAsRead(id);
      fetchNotifications();
    } catch (e) {
      console.error(e);
    }
  };

  if (!user) {
    return (
      <div className="card" style={{ padding: '3rem', textAlign: 'center', maxWidth: '450px', margin: '3rem auto' }}>
        <h3>Authentication Required</h3>
        <p style={{ color: 'var(--text-muted)', margin: '1rem 0' }}>Please log in to view notifications.</p>
        <button className="btn btn-primary" onClick={() => setActivePage('login')}>Sign In</button>
      </div>
    );
  }

  return (
    <div style={{ maxWidth: '750px', margin: '0 auto' }}>
      <div style={{ marginBottom: '1.5rem' }}>
        <h2 style={{ fontSize: '1.75rem', fontWeight: 700 }}>Notifications</h2>
        <p style={{ color: 'var(--text-muted)' }}>Real-time updates regarding your reservations and cancellations</p>
      </div>

      {loading ? (
        <div style={{ textAlign: 'center', padding: '3rem' }}>Loading notifications...</div>
      ) : notifications.length === 0 ? (
        <div className="card" style={{ padding: '3rem', textAlign: 'center' }}>
          <Bell size={48} style={{ color: 'var(--text-light)', margin: '0 auto 1rem' }} />
          <h3>No notifications yet</h3>
          <p style={{ color: 'var(--text-muted)' }}>You will receive notifications here whenever you book or cancel a room.</p>
        </div>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.85rem' }}>
          {notifications.map((n) => (
            <div
              key={n.notificationId}
              className="card"
              style={{
                padding: '1.25rem',
                borderLeft: n.type === 'BOOKING_CONFIRMED' ? '4px solid var(--success)' : '4px solid var(--danger)',
                background: n.status === 'UNREAD' ? '#f0fdf4' : 'white',
                display: 'flex',
                alignItems: 'flex-start',
                justifyContent: 'space-between',
                gap: '1rem'
              }}
            >
              <div style={{ display: 'flex', gap: '0.85rem' }}>
                <div style={{
                  padding: '0.5rem',
                  borderRadius: '50%',
                  background: n.type === 'BOOKING_CONFIRMED' ? 'var(--success-bg)' : 'var(--danger-bg)',
                  color: n.type === 'BOOKING_CONFIRMED' ? 'var(--success)' : 'var(--danger)',
                  marginTop: '2px'
                }}>
                  {n.type === 'BOOKING_CONFIRMED' ? <CheckCircle2 size={20} /> : <CalendarX size={20} />}
                </div>
                <div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', marginBottom: '0.25rem' }}>
                    <span style={{ fontWeight: 700, fontSize: '0.95rem' }}>
                      {n.type === 'BOOKING_CONFIRMED' ? 'Reservation Confirmed' : 'Reservation Cancelled'}
                    </span>
                    <span className={`badge ${n.status === 'UNREAD' ? 'badge-warning' : 'badge-secondary'}`}>
                      {n.status}
                    </span>
                  </div>
                  <p style={{ fontSize: '0.9rem', color: 'var(--text-main)' }}>{n.message}</p>
                  <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: '0.35rem', display: 'block' }}>
                    {new Date(n.createdAt).toLocaleString()}
                  </span>
                </div>
              </div>

              {n.status === 'UNREAD' && (
                <button
                  className="btn btn-secondary btn-sm"
                  onClick={() => handleMarkAsRead(n.notificationId)}
                  title="Mark as read"
                >
                  <Check size={14} /> Read
                </button>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
