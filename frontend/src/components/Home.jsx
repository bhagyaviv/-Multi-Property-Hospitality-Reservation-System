import React from 'react';
import { Hotel, Bed, ShieldCheck, CheckCircle2, ArrowRight } from 'lucide-react';

export default function Home({ setActivePage }) {
  return (
    <div>
      <div className="hero-section">
        <span className="badge badge-primary" style={{ width: 'fit-content', background: 'rgba(255,255,255,0.2)', color: 'white' }}>
          Next-Gen Hospitality Reservation
        </span>
        <h1 className="hero-title">
          Multi-Property Hospitality & Reservation System
        </h1>
        <p className="hero-subtitle">
          Experience seamless, double-booking protected room reservations across premium resorts, hotels, and luxury suites powered by scalable microservices.
        </p>

        <div style={{ display: 'flex', gap: '1rem', marginTop: '1rem' }}>
          <button
            className="btn btn-primary"
            style={{ background: 'white', color: '#1e3a8a', fontWeight: 700 }}
            onClick={() => setActivePage('properties')}
          >
            Explore Properties <ArrowRight size={16} />
          </button>
          <button
            className="btn btn-secondary"
            style={{ background: 'rgba(255,255,255,0.1)', color: 'white', borderColor: 'rgba(255,255,255,0.3)' }}
            onClick={() => setActivePage('rooms')}
          >
            Check Available Rooms
          </button>
        </div>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: '1.5rem', marginBottom: '3rem' }}>
        <div className="card" style={{ padding: '1.5rem', display: 'flex', gap: '1rem', flexDirection: 'row', alignItems: 'flex-start' }}>
          <div style={{ background: '#dbeafe', color: '#2563eb', padding: '0.85rem', borderRadius: '12px' }}>
            <Hotel size={28} />
          </div>
          <div>
            <h3 style={{ fontSize: '1.1rem', marginBottom: '0.35rem' }}>Multi-Property Support</h3>
            <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem' }}>
              Browse and reserve accommodations across distinct physical properties, luxury villas, and boutique hotels.
            </p>
          </div>
        </div>

        <div className="card" style={{ padding: '1.5rem', display: 'flex', gap: '1rem', flexDirection: 'row', alignItems: 'flex-start' }}>
          <div style={{ background: '#dcfce7', color: '#16a34a', padding: '0.85rem', borderRadius: '12px' }}>
            <ShieldCheck size={28} />
          </div>
          <div>
            <h3 style={{ fontSize: '1.1rem', marginBottom: '0.35rem' }}>Zero Double-Booking</h3>
            <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem' }}>
              Atomic concurrency control and overlap algorithms guarantee that no room can ever be booked twice for overlapping dates.
            </p>
          </div>
        </div>

        <div className="card" style={{ padding: '1.5rem', display: 'flex', gap: '1rem', flexDirection: 'row', alignItems: 'flex-start' }}>
          <div style={{ background: '#fef3c7', color: '#d97706', padding: '0.85rem', borderRadius: '12px' }}>
            <Bed size={28} />
          </div>
          <div>
            <h3 style={{ fontSize: '1.1rem', marginBottom: '0.35rem' }}>Live Notifications</h3>
            <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem' }}>
              Instant event-driven notifications for confirmations and cancellations recorded across decoupled microservices.
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}
