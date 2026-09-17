import React, { useState, useEffect } from 'react';
import { roomAPI } from '../services/api';
import { Bed, Users, Filter, CheckCircle2 } from 'lucide-react';

export default function RoomList({ setActivePage, setSelectedRoomForBooking }) {
  const [rooms, setRooms] = useState([]);
  const [filterType, setFilterType] = useState('ALL');
  const [onlyAvailable, setOnlyAvailable] = useState(false);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    setLoading(true);
    const apiCall = onlyAvailable ? roomAPI.getAvailable() : roomAPI.getAll();
    apiCall
      .then((res) => setRooms(res.data))
      .catch((err) => console.error(err))
      .finally(() => setLoading(false));
  }, [onlyAvailable]);

  const filteredRooms = rooms.filter((r) => {
    if (filterType === 'ALL') return true;
    return r.roomType.toLowerCase() === filterType.toLowerCase();
  });

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.5rem', flexWrap: 'wrap', gap: '1rem' }}>
        <div>
          <h2 style={{ fontSize: '1.75rem', fontWeight: 700 }}>Browse All Rooms</h2>
          <p style={{ color: 'var(--text-muted)' }}>Find the perfect room across all properties</p>
        </div>

        <div style={{ display: 'flex', gap: '1rem', alignItems: 'center', flexWrap: 'wrap' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
            <Filter size={16} style={{ color: 'var(--text-muted)' }} />
            <select
              value={filterType}
              onChange={(e) => setFilterType(e.target.value)}
              style={{ width: '160px', padding: '0.45rem 0.75rem' }}
            >
              <option value="ALL">All Room Types</option>
              <option value="Standard Single">Single</option>
              <option value="Deluxe Double">Double</option>
              <option value="Executive Suite">Suite</option>
              <option value="Presidential Suite">Presidential</option>
            </select>
          </div>

          <label style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', cursor: 'pointer', fontSize: '0.9rem', fontWeight: 500 }}>
            <input
              type="checkbox"
              checked={onlyAvailable}
              onChange={(e) => setOnlyAvailable(e.target.checked)}
              style={{ width: 'auto' }}
            />
            Show Available Only
          </label>
        </div>
      </div>

      {loading ? (
        <div style={{ textAlign: 'center', padding: '3rem', color: 'var(--text-muted)' }}>Loading rooms...</div>
      ) : filteredRooms.length === 0 ? (
        <div className="card" style={{ padding: '3rem', textAlign: 'center' }}>
          <h3>No rooms match your filter criteria</h3>
          <p style={{ color: 'var(--text-muted)' }}>Try choosing "All Room Types" or deselecting "Show Available Only".</p>
        </div>
      ) : (
        <div className="card-grid">
          {filteredRooms.map((room) => (
            <div key={room.roomId} className="card">
              <div className="card-body">
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                  <div>
                    <span style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>Property #{room.propertyId}</span>
                    <h3 style={{ fontSize: '1.25rem', fontWeight: 700 }}>Room #{room.roomNumber}</h3>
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
                  <span>Capacity: {room.capacity} Person(s)</span>
                </div>

                <div style={{ marginTop: '0.5rem' }}>
                  <span style={{ fontSize: '1.35rem', fontWeight: 800, color: 'var(--primary)' }}>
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
                  {room.availabilityStatus === 'AVAILABLE' ? 'Reserve This Room' : 'Unavailable'}
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
