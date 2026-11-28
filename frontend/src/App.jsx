import React, { useState } from 'react';
import { AuthProvider } from './context/AuthContext';
import Navbar from './components/Navbar';
import Home from './components/Home';
import Login from './components/Login';
import Register from './components/Register';
import PropertyList from './components/PropertyList';
import PropertyDetails from './components/PropertyDetails';
import RoomList from './components/RoomList';
import BookingModal from './components/BookingModal';
import MyBookings from './components/MyBookings';
import Notifications from './components/Notifications';
import AdminDashboard from './components/AdminDashboard';
import AiAssistant from './components/AiAssistant';

export default function App() {
  const [activePage, setActivePage] = useState('home');
  const [selectedPropertyId, setSelectedPropertyId] = useState(null);
  const [selectedRoomForBooking, setSelectedRoomForBooking] = useState(null);
  const [aiPrefillDates, setAiPrefillDates] = useState({ checkIn: '', checkOut: '' });

  return (
    <AuthProvider>
      <div className="app-container">
        <Navbar activePage={activePage} setActivePage={setActivePage} />

        <main className="main-content">
          {activePage === 'home' && <Home setActivePage={setActivePage} />}

          {activePage === 'properties' && (
            <PropertyList
              setActivePage={setActivePage}
              setSelectedPropertyId={setSelectedPropertyId}
            />
          )}

          {activePage === 'property-details' && (
            <PropertyDetails
              propertyId={selectedPropertyId}
              setActivePage={setActivePage}
              setSelectedRoomForBooking={setSelectedRoomForBooking}
            />
          )}

          {activePage === 'rooms' && (
            <RoomList
              setActivePage={setActivePage}
              setSelectedRoomForBooking={setSelectedRoomForBooking}
            />
          )}

          {activePage === 'booking-modal' && (
            <BookingModal
              room={selectedRoomForBooking}
              initialCheckIn={aiPrefillDates.checkIn}
              initialCheckOut={aiPrefillDates.checkOut}
              setActivePage={setActivePage}
            />
          )}

          {activePage === 'ai-assistant' && (
            <AiAssistant
              setActivePage={setActivePage}
              setSelectedRoomForBooking={setSelectedRoomForBooking}
              setAiPrefillDates={setAiPrefillDates}
            />
          )}

          {activePage === 'my-bookings' && (
            <MyBookings setActivePage={setActivePage} />
          )}

          {activePage === 'notifications' && (
            <Notifications setActivePage={setActivePage} />
          )}

          {activePage === 'admin' && (
            <AdminDashboard setActivePage={setActivePage} />
          )}

          {activePage === 'login' && <Login setActivePage={setActivePage} />}

          {activePage === 'register' && <Register setActivePage={setActivePage} />}
        </main>

        <footer className="footer">
          <p>© 2026 GrandStay Hospitality Services. Scalable Microservices Architecture. All rights reserved.</p>
        </footer>
      </div>
    </AuthProvider>
  );
}
