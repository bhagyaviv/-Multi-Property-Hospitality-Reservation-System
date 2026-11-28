import React, { useState, useEffect } from 'react';
import { useAuth } from '../context/AuthContext';
import { notificationAPI } from '../services/api';
import { Hotel, Bell, CalendarCheck, ShieldCheck, LogOut, LogIn, UserPlus, Sparkles } from 'lucide-react';

export default function Navbar({ activePage, setActivePage }) {
  const { user, isAdmin, logout } = useAuth();
  const [unreadCount, setUnreadCount] = useState(0);

  useEffect(() => {
    if (user) {
      notificationAPI.getByUser(user.userId)
        .then((res) => {
          const unread = res.data.filter((n) => n.status === 'UNREAD').length;
          setUnreadCount(unread);
        })
        .catch(() => {});
    }
  }, [user, activePage]);

  return (
    <nav className="navbar">
      <div className="nav-content">
        <div className="brand" onClick={() => setActivePage('home')} style={{ cursor: 'pointer' }}>
          <div className="brand-icon">
            <Hotel size={22} />
          </div>
          <span>GrandStay</span>
        </div>

        <div className="nav-links">
          <button
            className={`nav-link ${activePage === 'home' ? 'active' : ''}`}
            onClick={() => setActivePage('home')}
          >
            Home
          </button>
          <button
            className={`nav-link ${activePage === 'properties' ? 'active' : ''}`}
            onClick={() => setActivePage('properties')}
          >
            Properties
          </button>
          <button
            className={`nav-link ${activePage === 'rooms' ? 'active' : ''}`}
            onClick={() => setActivePage('rooms')}
          >
            Rooms
          </button>
          <button
            className={`nav-link ${activePage === 'ai-assistant' ? 'active' : ''}`}
            onClick={() => setActivePage('ai-assistant')}
            style={{ color: activePage === 'ai-assistant' ? undefined : 'var(--primary)', fontWeight: 600 }}
          >
            <Sparkles size={16} />
            AI Assistant
          </button>

          {user && (
            <>
              <button
                className={`nav-link ${activePage === 'my-bookings' ? 'active' : ''}`}
                onClick={() => setActivePage('my-bookings')}
              >
                <CalendarCheck size={16} />
                My Bookings
              </button>

              <button
                className={`nav-link ${activePage === 'notifications' ? 'active' : ''}`}
                onClick={() => setActivePage('notifications')}
                style={{ position: 'relative' }}
              >
                <Bell size={16} />
                Notifications
                {unreadCount > 0 && (
                  <span
                    style={{
                      position: 'absolute',
                      top: '2px',
                      right: '2px',
                      background: 'var(--danger)',
                      color: 'white',
                      fontSize: '0.65rem',
                      borderRadius: '50%',
                      padding: '2px 5px',
                      fontWeight: 'bold'
                    }}
                  >
                    {unreadCount}
                  </span>
                )}
              </button>
            </>
          )}

          {isAdmin && (
            <button
              className={`nav-link ${activePage === 'admin' ? 'active' : ''}`}
              onClick={() => setActivePage('admin')}
              style={{ color: '#7c3aed', fontWeight: 600 }}
            >
              <ShieldCheck size={16} />
              Admin Portal
            </button>
          )}
        </div>

        <div className="nav-actions">
          {user ? (
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.8rem' }}>
              <div style={{ textAlign: 'right' }}>
                <div style={{ fontWeight: 600, fontSize: '0.88rem' }}>{user.name}</div>
                <span className={`badge ${isAdmin ? 'badge-warning' : 'badge-primary'}`} style={{ fontSize: '0.65rem' }}>
                  {user.role}
                </span>
              </div>
              <button
                className="btn btn-secondary btn-sm"
                onClick={() => {
                  logout();
                  setActivePage('login');
                }}
              >
                <LogOut size={14} />
                Logout
              </button>
            </div>
          ) : (
            <div style={{ display: 'flex', gap: '0.5rem' }}>
              <button
                className="btn btn-secondary btn-sm"
                onClick={() => setActivePage('login')}
              >
                <LogIn size={14} />
                Login
              </button>
              <button
                className="btn btn-primary btn-sm"
                onClick={() => setActivePage('register')}
              >
                <UserPlus size={14} />
                Register
              </button>
            </div>
          )}
        </div>
      </div>
    </nav>
  );
}
