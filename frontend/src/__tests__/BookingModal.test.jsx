import React from 'react';
import { render, screen } from '@testing-library/react';
import '@testing-library/jest-dom';
import { describe, it, expect, vi } from 'vitest';
import BookingModal from '../components/BookingModal';

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({ user: { userId: 1, name: 'Alice', email: 'alice@example.com' } })
}));

vi.mock('../services/api', () => ({
  bookingAPI: {
    create: vi.fn(),
    pay: vi.fn()
  }
}));

describe('BookingModal', () => {
  it('renders room details and prefilled AI check-in/check-out dates', () => {
    const room = {
      roomId: 101,
      roomNumber: '101',
      roomType: 'Deluxe Double',
      price: 180,
      capacity: 2
    };

    render(
      <BookingModal
        room={room}
        initialCheckIn="2026-12-20"
        initialCheckOut="2026-12-22"
        setActivePage={vi.fn()}
      />
    );

    expect(screen.getByText(/Book Room #101/i)).toBeInTheDocument();
    expect(screen.getByText('Deluxe Double')).toBeInTheDocument();
    expect(screen.getByDisplayValue('2026-12-20')).toBeInTheDocument();
    expect(screen.getByDisplayValue('2026-12-22')).toBeInTheDocument();
  });
});
