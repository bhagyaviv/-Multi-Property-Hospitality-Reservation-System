import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import '@testing-library/jest-dom';
import { describe, it, expect, vi } from 'vitest';
import MyBookings from '../components/MyBookings';

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({ user: { userId: 7, name: 'Alice', email: 'alice@example.com' } })
}));

vi.mock('../services/api', () => ({
  bookingAPI: {
    getByUser: vi.fn().mockResolvedValue({
      data: [
        {
          bookingId: 12,
          userId: 7,
          roomId: 101,
          checkInDate: '2026-12-20',
          checkOutDate: '2026-12-22',
          bookingDate: '2026-11-29T00:00:00',
          status: 'CONFIRMED',
          paymentStatus: 'PAID',
          totalAmount: 17000,
          emailSent: true,
          emailStatus: 'SENT',
          emailRecipient: 'alice@example.com'
        }
      ]
    }),
    pay: vi.fn(),
    cancel: vi.fn()
  }
}));

describe('MyBookings', () => {
  it('renders confirmed booking details and email delivery status', async () => {
    render(<MyBookings setActivePage={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByText('#12')).toBeInTheDocument();
      expect(screen.getByText('CONFIRMED')).toBeInTheDocument();
      expect(screen.getByText(/Email: SENT/i)).toBeInTheDocument();
    });
  });
});
