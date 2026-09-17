import React, { useState, useEffect } from 'react';
import { propertyAPI, roomAPI } from '../services/api';
import { MapPin, Phone, Building2, Bed, Users, ArrowLeft } from 'lucide-react';

export default function PropertyDetails({ propertyId, setActivePage, setSelectedRoomForBooking }) {
  const [property, setProperty] = useState(null);
  const [rooms, setRooms] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!propertyId) return;

    setLoading(true);
    Promise.all([
      propertyAPI.getById(propertyId),
      roomAPI.getByProperty(propertyId)
    ])
      .then(([propRes, roomsRes]) => {
        setProperty(propRes.data);
        setRooms(roomsRes.data);
      })
      .catch((err) => console.error(err))
      .finally(() => setLoading(false));
  }, [propertyId]);

  if (loading) {
    return <div style={{ textAlign: 'center', padding: '3rem' }}>Loading property details...</div>;
  }

  if (!property) {
    return (
      <div className="card" style={{ padding: '2rem', textAlign: 'center' }}>
        <h3>Property not found</h3>
        <button className="btn btn-secondary" onClick={() => setActivePage('properties')}>
          Back to Properties
        </button>
      </div>
    );
  }

  return (
    <div>
      <button
        className="btn btn-secondary btn-sm"
        onClick={() => setActivePage('properties')}
        style={{ marginBottom: '1.25rem' }}
      >
        <ArrowLeft size={16} /> Back to Properties
      </button>

      <div className="card" style={{ marginBottom: '2rem', overflow: 'hidden' }}>
        <div style={{ background: 'linear-gradient(135deg, #1e3a8a, #3b82f6)', color: 'white', padding: '2.5rem' }}>
          <h1 style={{ fontSize: '2rem', fontWeight: 800, marginBottom: '0.5rem' }}>{property.name}</h1>
          <div style={{ display: 'flex', gap: '1.5rem', flexWrap: 'wrap', opacity: 0.9 }}>
            <span style={{ display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
              <MapPin size={16} /> {property.location}
            </span>
            <span style={{ display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
              <Phone size={16} /> {property.contact}
            </span>
          </div>
        </div>
        <div style={{ padding: '1.5rem' }}>
          <h3 style={{ fontSize: '1.1rem', marginBottom: '0.5rem' }}>About this Property</h3>
          <p style={{ color: 'var(--text-muted)' }}>
            {property.description || 'Welcome to this premier destination offering luxury rooms and modern hospitality amenities.'}
          </p>
        </div>
      </div>

      <h2 style={{ fontSize: '1.5rem', fontWeight: 700, marginBottom: '1rem' }}>
        Available Rooms at this Property ({rooms.length})
      </h2>

      {rooms.length === 0 ? (
        <div className="card" style={{ padding: '2rem', textAlign: 'center', color: 'var(--text-muted)' }}>
          No rooms currently registered for this property.
        </div>
      ) : (
        <div className="card-grid">
          {rooms.map((room) => (
            <div key={room.roomId} className="card">
              <div className="card-body">
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                  <div>
                    <span style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>Room Number</span>
                    <h3 style={{ fontSize: '1.3rem', fontWeight: 700 }}>#{room.roomNumber}</h3>
                  </div>
                  <span className={`badge ${room.availabilityStatus === 'AVAILABLE' ? 'badge-success' : 'badge-danger'}`}>
                    {room.availabilityStatus}
                  </span>
                </div>

                <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', marginTop: '0.5rem' }}>
                  <Bed size={16} style={{ color: 'var(--primary)' }} />
                  <span style={{ fontWeight: 600 }}>{room.roomType}</span>
                </div>

                <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', color: 'var(--text-muted)', fontSize: '0.9rem' }}>
                  <Users size={16} />
                  <span>Up to {room.capacity} Guests</span>
                </div>

                <div style={{ marginTop: '0.5rem' }}>
                  <span style={{ fontSize: '1.4rem', fontWeight: 800, color: 'var(--primary)' }}>
                    ${room.price}
                  </span>
                  <span style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}> / night</span>
                </div>
              </div>

              <div className="card-footer">
                <button
                  className="btn btn-primary btn-sm"
                  style={{ width: '100%' }}
                  disabled={room.availabilityStatus !== 'AVAILABLE'}
                  onClick={() => {
                    setSelectedRoomForBooking(room);
                    setActivePage('booking-modal');
                  }}
                >
                  {room.availabilityStatus === 'AVAILABLE' ? 'Book Room' : 'Unavailable'}
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
