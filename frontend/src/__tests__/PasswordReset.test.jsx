import React from 'react';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import '@testing-library/jest-dom';
import { describe, it, expect, vi } from 'vitest';
import ForgotPassword from '../components/ForgotPassword';
import ResetPassword from '../components/ResetPassword';

const mockForgot = vi.fn().mockResolvedValue({
  data: { message: 'If an account exists for this email address, password reset instructions have been sent.' }
});
const mockReset = vi.fn().mockResolvedValue({
  data: { message: 'Your password has been reset successfully. Please sign in with your new password.' }
});

vi.mock('../services/api', () => ({
  authAPI: {
    forgotPassword: (...args) => mockForgot(...args),
    resetPassword: (...args) => mockReset(...args)
  }
}));

describe('ForgotPassword & ResetPassword', () => {
  it('validates email and submits forgot password request', async () => {
    render(<ForgotPassword setActivePage={vi.fn()} />);

    const emailInput = screen.getByLabelText(/Registered Email Address/i);
    fireEvent.change(emailInput, { target: { value: 'bad-email' } });
    fireEvent.click(screen.getByRole('button', { name: /Send Reset Link/i }));
    expect(screen.getByText(/Please enter a valid email address/i)).toBeInTheDocument();

    fireEvent.change(emailInput, { target: { value: 'alice@example.com' } });
    fireEvent.click(screen.getByRole('button', { name: /Send Reset Link/i }));

    await waitFor(() => {
      expect(mockForgot).toHaveBeenCalledWith('alice@example.com');
      expect(screen.getByText(/If an account exists/i)).toBeInTheDocument();
    });
  });

  it('blocks reset form when token is absent', () => {
    render(<ResetPassword token="" setActivePage={vi.fn()} />);
    expect(screen.getByText(/Invalid or Missing Reset Token/i)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Reset Password/i })).not.toBeInTheDocument();
  });

  it('validates password strength/match and submits valid reset', async () => {
    render(<ResetPassword token="valid-token-123" setActivePage={vi.fn()} />);

    const newInput = screen.getByLabelText(/^New Password$/i);
    const confirmInput = screen.getByLabelText(/^Confirm Password$/i);

    fireEvent.change(newInput, { target: { value: 'weak' } });
    fireEvent.change(confirmInput, { target: { value: 'weak' } });
    fireEvent.click(screen.getByRole('button', { name: /Reset Password/i }));
    expect(screen.getByText(/at least 8 characters/i)).toBeInTheDocument();

    fireEvent.change(newInput, { target: { value: 'StrongPass@2026' } });
    fireEvent.change(confirmInput, { target: { value: 'Mismatch@2026' } });
    fireEvent.click(screen.getByRole('button', { name: /Reset Password/i }));
    expect(screen.getByText(/do not match/i)).toBeInTheDocument();

    fireEvent.change(confirmInput, { target: { value: 'StrongPass@2026' } });
    fireEvent.click(screen.getByRole('button', { name: /Reset Password/i }));

    await waitFor(() => {
      expect(mockReset).toHaveBeenCalledWith({
        token: 'valid-token-123',
        newPassword: 'StrongPass@2026',
        confirmPassword: 'StrongPass@2026'
      });
      expect(screen.getByText(/password has been reset successfully/i)).toBeInTheDocument();
    });
  });
});
