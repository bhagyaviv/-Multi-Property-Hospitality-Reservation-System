import React from 'react';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import '@testing-library/jest-dom';
import { describe, it, expect, vi } from 'vitest';
import Login from '../components/Login';

const mockLogin = vi.fn();
const mockApiLogin = vi.fn();

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({ login: mockLogin })
}));

vi.mock('../services/api', () => ({
  authAPI: {
    login: (...args) => mockApiLogin(...args)
  }
}));

describe('Login', () => {
  it('submits credentials, logs in customer, and supports Forgot Password navigation', async () => {
    const setActivePage = vi.fn();
    mockApiLogin.mockResolvedValueOnce({
      data: { token: 'jwt-123', userId: 5, name: 'Alice', email: 'alice@example.com', role: 'USER' }
    });

    render(<Login setActivePage={setActivePage} />);

    fireEvent.click(screen.getByRole('button', { name: /Forgot Password\?/i }));
    expect(setActivePage).toHaveBeenCalledWith('forgot-password');

    fireEvent.change(screen.getByPlaceholderText(/alex@example.com/i), {
      target: { value: 'alice@example.com' }
    });
    fireEvent.change(screen.getByPlaceholderText(/••••/i), {
      target: { value: 'Secret@123' }
    });
    fireEvent.click(screen.getByRole('button', { name: /Sign In/i }));

    await waitFor(() => {
      expect(mockApiLogin).toHaveBeenCalledWith({ email: 'alice@example.com', password: 'Secret@123' });
      expect(mockLogin).toHaveBeenCalled();
      expect(setActivePage).toHaveBeenCalledWith('properties');
    });
  });

  it('shows error message when login fails', async () => {
    mockApiLogin.mockRejectedValueOnce({ customMessage: 'Invalid email or password' });
    render(<Login setActivePage={vi.fn()} />);

    fireEvent.change(screen.getByPlaceholderText(/alex@example.com/i), {
      target: { value: 'bad@example.com' }
    });
    fireEvent.change(screen.getByPlaceholderText(/••••/i), {
      target: { value: 'wrong' }
    });
    fireEvent.click(screen.getByRole('button', { name: /Sign In/i }));

    await waitFor(() => {
      expect(screen.getByText(/Invalid email or password/i)).toBeInTheDocument();
    });
  });
});
