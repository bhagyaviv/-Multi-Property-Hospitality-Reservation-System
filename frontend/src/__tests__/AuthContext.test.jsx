import React from 'react';
import { render, screen, fireEvent } from '@testing-library/react';
import '@testing-library/jest-dom';
import { describe, it, expect, beforeEach } from 'vitest';
import { AuthProvider, useAuth } from '../context/AuthContext';

function AuthProbe() {
  const { user, isAdmin, login, logout } = useAuth();
  return (
    <div>
      <div data-testid="user-email">{user ? user.email : 'NONE'}</div>
      <div data-testid="is-admin">{isAdmin ? 'YES' : 'NO'}</div>
      <button onClick={() => login({ token: 'tok', userId: 1, name: 'Admin', email: 'admin@grandstay.com', role: 'ADMIN' })}>
        DoLogin
      </button>
      <button onClick={logout}>DoLogout</button>
    </div>
  );
}

describe('AuthContext', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it('persists login state, exposes isAdmin, and clears on logout', () => {
    render(
      <AuthProvider>
        <AuthProbe />
      </AuthProvider>
    );

    expect(screen.getByTestId('user-email')).toHaveTextContent('NONE');
    expect(screen.getByTestId('is-admin')).toHaveTextContent('NO');

    fireEvent.click(screen.getByText('DoLogin'));
    expect(screen.getByTestId('user-email')).toHaveTextContent('admin@grandstay.com');
    expect(screen.getByTestId('is-admin')).toHaveTextContent('YES');
    expect(localStorage.getItem('token')).toBe('tok');

    fireEvent.click(screen.getByText('DoLogout'));
    expect(screen.getByTestId('user-email')).toHaveTextContent('NONE');
    expect(localStorage.getItem('token')).toBeNull();
  });
});
