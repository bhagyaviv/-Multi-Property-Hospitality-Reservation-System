import React from 'react';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import '@testing-library/jest-dom';
import { describe, it, expect, vi } from 'vitest';
import AiAssistant from '../components/AiAssistant';

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({ user: { userId: 1, name: 'Alice', email: 'alice@example.com' } })
}));

const mockChat = vi.fn().mockResolvedValue({
  data: {
    reply: 'Top pick: Azure Bay Resort in Goa',
    providerMode: 'DETERMINISTIC_FALLBACK',
    availabilityVerified: true,
    warnings: [],
    followUpQuestions: [],
    recommendations: [
      {
        propertyId: 1,
        propertyName: 'Azure Bay Resort',
        location: 'Goa, India',
        roomId: 101,
        roomNumber: '101',
        roomType: 'Deluxe Double',
        pricePerNight: 180,
        estimatedTotalPrice: 360,
        nights: 2,
        capacity: 2,
        availabilityStatus: 'AVAILABLE',
        availabilityVerified: true,
        matchScore: 92,
        matchedAmenities: ['pool', 'wifi'],
        whyRecommended: 'Located in Goa • Available for selected dates'
      }
    ],
    comparisons: []
  }
});

vi.mock('../services/api', () => ({
  aiAPI: {
    chat: (...args) => mockChat(...args),
    compare: vi.fn()
  },
  propertyAPI: {
    getAll: vi.fn().mockResolvedValue({ data: [] })
  }
}));

describe('AiAssistant', () => {
  it('renders recommendations and hands off selected room to BookingModal', async () => {
    const setActivePage = vi.fn();
    const setSelectedRoomForBooking = vi.fn();
    const setAiPrefillDates = vi.fn();

    render(
      <AiAssistant
        setActivePage={setActivePage}
        setSelectedRoomForBooking={setSelectedRoomForBooking}
        setAiPrefillDates={setAiPrefillDates}
      />
    );

    const input = screen.getByPlaceholderText(/Ask GrandStay AI/i);
    fireEvent.change(input, { target: { value: 'Beach stay in Goa' } });
    fireEvent.click(screen.getByRole('button', { name: /Ask AI/i }));

    await waitFor(() => {
      expect(screen.getByText('Azure Bay Resort')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Select & Book/i }));
    expect(setSelectedRoomForBooking).toHaveBeenCalledWith(
      expect.objectContaining({ roomId: 101, roomNumber: '101' })
    );
    expect(setActivePage).toHaveBeenCalledWith('booking-modal');
  });
});
