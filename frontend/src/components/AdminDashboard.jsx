import React, { useState, useEffect } from 'react';
import { useAuth } from '../context/AuthContext';
import { propertyAPI, roomAPI, bookingAPI } from '../services/api';
import { ShieldCheck, Plus, Trash2, Edit3, Building2, Bed, CalendarCheck, AlertCircle, CheckCircle2 } from 'lucide-react';

export default function AdminDashboard({ setActivePage }) {
  const { user, isAdmin } = useAuth();
  const [activeTab, setActiveTab] = useState('properties'); // properties, rooms, bookings

  const [properties, setProperties] = useState([]);
  const [rooms, setRooms] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  // Forms
  const [newProperty, setNewProperty] = useState({ name: '', location: '', description: '', contact: '' });
  const [newRoom, setNewRoom] = useState({ propertyId: '', roomNumber: '', roomType: 'Standard Single', price: '', capacity: '2', availabilityStatus: 'AVAILABLE' });

  const loadData = () => {
    setError('');
    propertyAPI.getAll()
      .then((res) => {
        setProperties(res.data);
        if (res.data.length > 0 && !newRoom.propertyId) {
          setNewRoom((prev) => ({ ...prev, propertyId: res.data[0].propertyId }));
        }
      })
      .catch((err) => setError(err.customMessage || 'Failed to load properties'));

    roomAPI.getAll()
      .then((res) => setRooms(res.data))
      .catch((err) => setError(err.customMessage || 'Failed to load rooms'));

    bookingAPI.getAll()
      .then((res) => setBookings(res.data))
      .catch((err) => setError(err.customMessage || 'Failed to load bookings'));
  };

  useEffect(() => {
    if (isAdmin) {
      loadData();
    }
  }, [isAdmin]);

  if (!user || !isAdmin) {
    return (
      <div className="card" style={{ padding: '3rem', textAlign: 'center', maxWidth: '480px', margin: '3rem auto' }}>
        <ShieldCheck size={48} style={{ color: 'var(--danger)', margin: '0 auto 1rem' }} />
        <h2>Access Denied</h2>
        <p style={{ color: 'var(--text-muted)', margin: '1rem 0' }}>
          You must be signed in with an Administrator account to access the Property & Room Management Portal.
        </p>
        <button className="btn btn-primary" onClick={() => setActivePage('login')}>
          Sign in as Admin
        </button>
      </div>
    );
  }

  // Handlers for Properties
  const handleCreateProperty = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      await propertyAPI.create(newProperty);
      setSuccess('Property registered successfully!');
      setNewProperty({ name: '', location: '', description: '', contact: '' });
      loadData();
    } catch (err) {
      setError(err.customMessage || 'Failed to register property');
    }
  };

  const handleDeleteProperty = async (id) => {
    if (!window.confirm('Delete this property and all linked items?')) return;
    try {
      await propertyAPI.delete(id);
      setSuccess('Property deleted successfully.');
      loadData();
    } catch (err) {
      setError(err.customMessage || 'Failed to delete property');
    }
  };

  // Handlers for Rooms
  const handleCreateRoom = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      const payload = {
        propertyId: Number(newRoom.propertyId),
        roomNumber: newRoom.roomNumber,
        roomType: newRoom.roomType,
        price: parseFloat(newRoom.price),
        capacity: parseInt(newRoom.capacity),
        availabilityStatus: newRoom.availabilityStatus
      };
      await roomAPI.create(payload);
      setSuccess('Room added successfully!');
      setNewRoom({ ...newRoom, roomNumber: '', price: '' });
      loadData();
    } catch (err) {
      setError(err.customMessage || 'Failed to create room');
    }
  };

  const handleDeleteRoom = async (id) => {
    if (!window.confirm('Are you sure you want to delete this room?')) return;
    try {
      await roomAPI.delete(id);
      setSuccess('Room deleted successfully.');
      loadData();
    } catch (err) {
      setError(err.customMessage || 'Failed to delete room');
    }
  };

  const handleToggleRoomStatus = async (room) => {
    const nextStatus = room.availabilityStatus === 'AVAILABLE' ? 'MAINTENANCE' : 'AVAILABLE';
    try {
      await roomAPI.updateAvailability(room.roomId, nextStatus);
      setSuccess(`Room #${room.roomNumber} status changed to ${nextStatus}`);
      loadData();
    } catch (err) {
      setError(err.customMessage || 'Failed to update status');
    }
  };

  const handleCancelBooking = async (bookingId) => {
    if (!window.confirm(`Are you sure you want to cancel booking #${bookingId}?`)) return;
    setError('');
    setSuccess('');
    try {
      await bookingAPI.cancel(bookingId);
      setSuccess(`Booking #${bookingId} has been cancelled and room availability released.`);
      loadData();
    } catch (err) {
      setError(err.customMessage || 'Failed to cancel booking');
    }
  };

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.5rem', flexWrap: 'wrap' }}>
        <div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
            <span className="badge badge-warning">Admin Console</span>
          </div>
          <h1 style={{ fontSize: '1.85rem', fontWeight: 800 }}>Hospitality Management Portal</h1>
        </div>

        {/* Tab switcher */}
        <div style={{ display: 'flex', gap: '0.5rem', background: '#e2e8f0', padding: '0.35rem', borderRadius: 'var(--radius-sm)' }}>
          <button
            className={`btn btn-sm ${activeTab === 'properties' ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => setActiveTab('properties')}
          >
            <Building2 size={15} /> Properties ({properties.length})
          </button>
          <button
            className={`btn btn-sm ${activeTab === 'rooms' ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => setActiveTab('rooms')}
          >
            <Bed size={15} /> Rooms ({rooms.length})
          </button>
          <button
            className={`btn btn-sm ${activeTab === 'bookings' ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => setActiveTab('bookings')}
          >
            <CalendarCheck size={15} /> All Bookings ({bookings.length})
          </button>
        </div>
      </div>

      {error && (
        <div className="alert alert-danger">
          <AlertCircle size={18} />
          <span>{error}</span>
        </div>
      )}

      {success && (
        <div className="alert alert-success">
          <CheckCircle2 size={18} />
          <span>{success}</span>
        </div>
      )}

      {/* TAB 1: PROPERTIES MANAGEMENT */}
      {activeTab === 'properties' && (
        <div style={{ display: 'grid', gridTemplateColumns: '1fr 2fr', gap: '1.5rem', alignItems: 'flex-start' }}>
          <div className="card" style={{ padding: '1.5rem' }}>
            <h3 style={{ fontSize: '1.15rem', fontWeight: 700, marginBottom: '1rem', display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <Plus size={18} /> Register New Property
            </h3>
            <form onSubmit={handleCreateProperty} style={{ display: 'flex', flexDirection: 'column', gap: '0.85rem' }}>
              <div>
                <label style={{ fontSize: '0.8rem', fontWeight: 600 }}>Property Name</label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Grand Azure Resort"
                  value={newProperty.name}
                  onChange={(e) => setNewProperty({ ...newProperty, name: e.target.value })}
                />
              </div>

              <div>
                <label style={{ fontSize: '0.8rem', fontWeight: 600 }}>Location</label>
                <input
                  type="text"
                  required
                  placeholder="e.g. Miami Beach, FL"
                  value={newProperty.location}
                  onChange={(e) => setNewProperty({ ...newProperty, location: e.target.value })}
                />
              </div>

              <div>
                <label style={{ fontSize: '0.8rem', fontWeight: 600 }}>Contact Info</label>
                <input
                  type="text"
                  required
                  placeholder="e.g. +1-800-555-0199"
                  value={newProperty.contact}
                  onChange={(e) => setNewProperty({ ...newProperty, contact: e.target.value })}
                />
              </div>

              <div>
                <label style={{ fontSize: '0.8rem', fontWeight: 600 }}>Description</label>
                <textarea
                  rows="3"
                  placeholder="Luxury beachfront property with private suites..."
                  value={newProperty.description}
                  onChange={(e) => setNewProperty({ ...newProperty, description: e.target.value })}
                />
              </div>

              <button type="submit" className="btn btn-primary" style={{ marginTop: '0.5rem' }}>
                Add Property
              </button>
            </form>
          </div>

          <div className="table-container">
            <table>
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Name</th>
                  <th>Location</th>
                  <th>Contact</th>
                  <th style={{ textAlign: 'right' }}>Actions</th>
                </tr>
              </thead>
              <tbody>
                {properties.length === 0 ? (
                  <tr>
                    <td colSpan="5" style={{ textAlign: 'center', padding: '2rem' }}>No properties added yet.</td>
                  </tr>
                ) : (
                  properties.map((p) => (
                    <tr key={p.propertyId}>
                      <td style={{ fontWeight: 700 }}>#{p.propertyId}</td>
                      <td style={{ fontWeight: 600 }}>{p.name}</td>
                      <td>{p.location}</td>
                      <td>{p.contact}</td>
                      <td style={{ textAlign: 'right' }}>
                        <button
                          className="btn btn-danger btn-sm"
                          onClick={() => handleDeleteProperty(p.propertyId)}
                          title="Delete property"
                        >
                          <Trash2 size={14} />
                        </button>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* TAB 2: ROOMS MANAGEMENT */}
      {activeTab === 'rooms' && (
        <div style={{ display: 'grid', gridTemplateColumns: '1fr 2.2fr', gap: '1.5rem', alignItems: 'flex-start' }}>
          <div className="card" style={{ padding: '1.5rem' }}>
            <h3 style={{ fontSize: '1.15rem', fontWeight: 700, marginBottom: '1rem', display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <Plus size={18} /> Add Room
            </h3>
            <form onSubmit={handleCreateRoom} style={{ display: 'flex', flexDirection: 'column', gap: '0.85rem' }}>
              <div>
                <label style={{ fontSize: '0.8rem', fontWeight: 600 }}>Select Property</label>
                <select
                  required
                  value={newRoom.propertyId}
                  onChange={(e) => setNewRoom({ ...newRoom, propertyId: e.target.value })}
                >
                  <option value="">-- Choose Property --</option>
                  {properties.map((p) => (
                    <option key={p.propertyId} value={p.propertyId}>
                      #{p.propertyId} - {p.name}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label style={{ fontSize: '0.8rem', fontWeight: 600 }}>Room Number</label>
                <input
                  type="text"
                  required
                  placeholder="e.g. 101, 204B"
                  value={newRoom.roomNumber}
                  onChange={(e) => setNewRoom({ ...newRoom, roomNumber: e.target.value })}
                />
              </div>

              <div>
                <label style={{ fontSize: '0.8rem', fontWeight: 600 }}>Room Type</label>
                <select
                  value={newRoom.roomType}
                  onChange={(e) => setNewRoom({ ...newRoom, roomType: e.target.value })}
                >
                  <option value="Standard Single">Standard Single</option>
                  <option value="Deluxe Double">Deluxe Double</option>
                  <option value="Executive Suite">Executive Suite</option>
                  <option value="Presidential Suite">Presidential Suite</option>
                </select>
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0.75rem' }}>
                <div>
                  <label style={{ fontSize: '0.8rem', fontWeight: 600 }}>Price ($/night)</label>
                  <input
                    type="number"
                    step="0.01"
                    min="1"
                    required
                    placeholder="150.00"
                    value={newRoom.price}
                    onChange={(e) => setNewRoom({ ...newRoom, price: e.target.value })}
                  />
                </div>
                <div>
                  <label style={{ fontSize: '0.8rem', fontWeight: 600 }}>Capacity</label>
                  <input
                    type="number"
                    min="1"
                    required
                    value={newRoom.capacity}
                    onChange={(e) => setNewRoom({ ...newRoom, capacity: e.target.value })}
                  />
                </div>
              </div>

              <div>
                <label style={{ fontSize: '0.8rem', fontWeight: 600 }}>Initial Status</label>
                <select
                  value={newRoom.availabilityStatus}
                  onChange={(e) => setNewRoom({ ...newRoom, availabilityStatus: e.target.value })}
                >
                  <option value="AVAILABLE">AVAILABLE</option>
                  <option value="BOOKED">BOOKED</option>
                  <option value="MAINTENANCE">MAINTENANCE</option>
                </select>
              </div>

              <button type="submit" className="btn btn-primary" style={{ marginTop: '0.5rem' }}>
                Save Room
              </button>
            </form>
          </div>

          <div className="table-container">
            <table>
              <thead>
                <tr>
                  <th>Room ID</th>
                  <th>Property</th>
                  <th>Room #</th>
                  <th>Type</th>
                  <th>Price</th>
                  <th>Capacity</th>
                  <th>Status</th>
                  <th style={{ textAlign: 'right' }}>Actions</th>
                </tr>
              </thead>
              <tbody>
                {rooms.length === 0 ? (
                  <tr>
                    <td colSpan="8" style={{ textAlign: 'center', padding: '2rem' }}>No rooms added yet.</td>
                  </tr>
                ) : (
                  rooms.map((r) => (
                    <tr key={r.roomId}>
                      <td style={{ fontWeight: 700 }}>#{r.roomId}</td>
                      <td>Property #{r.propertyId}</td>
                      <td style={{ fontWeight: 600 }}>#{r.roomNumber}</td>
                      <td>{r.roomType}</td>
                      <td>${r.price}</td>
                      <td>{r.capacity}</td>
                      <td>
                        <button
                          onClick={() => handleToggleRoomStatus(r)}
                          className={`badge ${r.availabilityStatus === 'AVAILABLE' ? 'badge-success' : 'badge-danger'}`}
                          title="Click to toggle availability"
                          style={{ cursor: 'pointer' }}
                        >
                          {r.availabilityStatus}
                        </button>
                      </td>
                      <td style={{ textAlign: 'right' }}>
                        <button
                          className="btn btn-danger btn-sm"
                          onClick={() => handleDeleteRoom(r.roomId)}
                          title="Delete room"
                        >
                          <Trash2 size={14} />
                        </button>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* TAB 3: ALL BOOKINGS */}
      {activeTab === 'bookings' && (
        <div className="table-container">
          <table>
            <thead>
              <tr>
                <th>Booking ID</th>
                <th>User ID</th>
                <th>Room ID</th>
                <th>Check-In</th>
                <th>Check-Out</th>
                <th>Payment</th>
                <th>Status</th>
                <th style={{ textAlign: 'right' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {bookings.length === 0 ? (
                <tr>
                  <td colSpan="8" style={{ textAlign: 'center', padding: '2rem' }}>No bookings found in system.</td>
                </tr>
              ) : (
                bookings.map((b) => {
                  const roomObj = rooms.find((r) => r.roomId === b.roomId);
                  const canCancel = b.status === 'CONFIRMED' || b.status === 'PENDING_PAYMENT';
                  return (
                  <tr key={b.bookingId}>
                    <td style={{ fontWeight: 700 }}>#{b.bookingId}</td>
                    <td>User #{b.userId}</td>
                    <td>
                      <div>Room #{b.roomId}</div>
                      {roomObj && roomObj.availabilityStatus !== 'AVAILABLE' && (
                        <div style={{ fontSize: '0.72rem', color: '#b45309', fontWeight: 600 }}>
                          ({roomObj.availabilityStatus})
                        </div>
                      )}
                    </td>
                    <td>{b.checkInDate}</td>
                    <td>{b.checkOutDate}</td>
                    <td>
                      <div style={{ fontWeight: 600 }}>{b.totalAmount != null ? `$${b.totalAmount.toFixed(2)}` : '—'}</div>
                      <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>{b.paymentStatus || 'N/A'}</div>
                    </td>
                    <td>
                      <span className={`badge ${
                        b.status === 'CONFIRMED'
                          ? 'badge-success'
                          : (b.status === 'CANCELLED' || b.status === 'EXPIRED')
                          ? 'badge-danger'
                          : 'badge-warning'
                      }`}>
                        {b.status}
                      </span>
                    </td>
                    <td style={{ textAlign: 'right' }}>
                      {canCancel ? (
                        <button
                          className="btn btn-danger btn-sm"
                          onClick={() => handleCancelBooking(b.bookingId)}
                          title="Cancel this booking"
                        >
                          Cancel
                        </button>
                      ) : (
                        <span style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>—</span>
                      )}
                    </td>
                  </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
