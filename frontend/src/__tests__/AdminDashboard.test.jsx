import React from 'react';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import '@testing-library/jest-dom';
import { describe, it, expect, vi } from 'vitest';
import AdminDashboard from '../components/AdminDashboard';

const mockCancel = vi.fn().mockResolvedValue({ data: { bookingId: 1, status: 'CANCELLED' } });

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({ isAdmin: true, user: { userId: 1, role: 'ADMIN' } })
}));

vi.mock('../services/api', () => ({
  propertyAPI: {
    getAll: vi.fn().mockResolvedValue({ data: [{ propertyId: 1, name: 'Azure Bay', location: 'Goa', contact: 'goa@grandstay.com' }] }),
    create: vi.fn(),
    delete: vi.fn()
  },
  roomAPI: {
    getAll: vi.fn().mockResolvedValue({ data: [{ roomId: 1, propertyId: 1, roomNumber: '101', roomType: 'Deluxe', price: 8500, capacity: 2, availabilityStatus: 'MAINTENANCE' }] }),
    create: vi.fn(),
    updateAvailability: vi.fn(),
    delete: vi.fn()
  },
  bookingAPI: {
    getAll: vi.fn().mockResolvedValue({
      data: [
        {
          bookingId: 1,
          userId: 3,
          roomId: 1,
          checkInDate: '2026-12-20',
          checkOutDate: '2026-12-22',
          totalAmount: 17000,
          paymentStatus: 'PAID',
          status: 'CONFIRMED'
        }
      ]
    }),
    cancel: (...args) => mockCancel(...args)
  }
}));

describe('AdminDashboard', () => {
  it('shows All Bookings tab and allows admin to cancel a booking', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);

    render(<AdminDashboard setActivePage={vi.fn()} />);

    const bookingsTab = await screen.findByRole('button', { name: /All Bookings \(1\)/i });
    fireEvent.click(bookingsTab);

    await waitFor(() => {
      expect(screen.getByText('#1')).toBeInTheDocument();
      expect(screen.getByText('(MAINTENANCE)')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Cancel/i }));

    await waitFor(() => {
      expect(mockCancel).toHaveBeenCalledWith(1);
    });
  });
});
