import React, { useState, useEffect } from 'react';
import { AuthProvider } from './context/AuthContext';
import Navbar from './components/Navbar';
import Home from './components/Home';
import Login from './components/Login';
import Register from './components/Register';
import ForgotPassword from './components/ForgotPassword';
import ResetPassword from './components/ResetPassword';
import PropertyList from './components/PropertyList';
import PropertyDetails from './components/PropertyDetails';
import RoomList from './components/RoomList';
import BookingModal from './components/BookingModal';
import MyBookings from './components/MyBookings';
import Notifications from './components/Notifications';
import AdminDashboard from './components/AdminDashboard';
import AiAssistant from './components/AiAssistant';

export default function App() {
  const resolveInitialRoute = () => {
    const path = window.location.pathname;
    if (path === '/forgot-password') return 'forgot-password';
    if (path === '/reset-password') return 'reset-password';
    return 'home';
  };

  const [activePage, setActivePageState] = useState(resolveInitialRoute);
  const [resetToken, setResetToken] = useState(() => new URLSearchParams(window.location.search).get('token') || '');
  const [selectedPropertyId, setSelectedPropertyId] = useState(null);
  const [selectedRoomForBooking, setSelectedRoomForBooking] = useState(null);
  const [aiPrefillDates, setAiPrefillDates] = useState({ checkIn: '', checkOut: '' });

  const setActivePage = (page) => {
    setActivePageState(page);
    if (page === 'forgot-password') {
      window.history.pushState({}, '', '/forgot-password');
    } else if (page === 'reset-password') {
      const qs = resetToken ? `?token=${encodeURIComponent(resetToken)}` : '';
      window.history.pushState({}, '', `/reset-password${qs}`);
    } else if (window.location.pathname === '/forgot-password' || window.location.pathname === '/reset-password') {
      window.history.pushState({}, '', '/');
    }
  };

  useEffect(() => {
    const onPopState = () => {
      const path = window.location.pathname;
      if (path === '/forgot-password') {
        setActivePageState('forgot-password');
      } else if (path === '/reset-password') {
        setResetToken(new URLSearchParams(window.location.search).get('token') || '');
        setActivePageState('reset-password');
      } else {
        setActivePageState('home');
      }
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, []);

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

          {activePage === 'forgot-password' && <ForgotPassword setActivePage={setActivePage} />}

          {activePage === 'reset-password' && <ResetPassword token={resetToken} setActivePage={setActivePage} />}
        </main>

        <footer className="footer">
          <p>© 2026 GrandStay Hospitality Services. Scalable Microservices Architecture. All rights reserved.</p>
        </footer>
      </div>
    </AuthProvider>
  );
}
