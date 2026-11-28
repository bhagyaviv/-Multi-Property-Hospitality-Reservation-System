import React, { useState, useEffect } from 'react';
import { useAuth } from '../context/AuthContext';
import { aiAPI, propertyAPI } from '../services/api';
import {
  Sparkles, Send, MapPin, Calendar, Users, DollarSign,
  CheckCircle2, AlertTriangle, ArrowRight, Scale, Loader2, Bot, User
} from 'lucide-react';

const EXAMPLE_PROMPTS = [
  'Find an available luxury room with pool and spa under ₹15,000 per night',
  'Suggest a family room for 4 guests with breakfast and WiFi',
  'Compare the top 2 GrandStay properties on price and amenities',
  'Budget-friendly stay under ₹6,000 for 2 guests'
];

const AMENITY_CHIPS = ['wifi', 'pool', 'spa', 'breakfast', 'sea view', 'parking', 'gym', 'balcony'];

export default function AiAssistant({ setActivePage, setSelectedRoomForBooking, setAiPrefillDates }) {
  const { user } = useAuth();
  const today = new Date().toISOString().split('T')[0];

  const [message, setMessage] = useState('');
  const [location, setLocation] = useState('');
  const [checkInDate, setCheckInDate] = useState('');
  const [checkOutDate, setCheckOutDate] = useState('');
  const [guests, setGuests] = useState('');
  const [maxBudget, setMaxBudget] = useState('');
  const [selectedAmenities, setSelectedAmenities] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [properties, setProperties] = useState([]);
  const [compareIds, setCompareIds] = useState([]);

  const [messages, setMessages] = useState([
    {
      role: 'assistant',
      reply: 'Hello! I am the GrandStay AI Travel Assistant. Tell me your destination, dates, budget, guest count, or preferred amenities and I will recommend verified available rooms.',
      recommendations: [],
      comparisons: [],
      followUpQuestions: [],
      warnings: []
    }
  ]);

  useEffect(() => {
    propertyAPI.getAll()
      .then((res) => setProperties(Array.isArray(res.data) ? res.data : []))
      .catch(() => {});
  }, []);

  const toggleAmenity = (amenity) => {
    setSelectedAmenities((prev) =>
      prev.includes(amenity) ? prev.filter((a) => a !== amenity) : [...prev, amenity]
    );
  };

  const toggleCompareProperty = (propertyId) => {
    setCompareIds((prev) => {
      if (prev.includes(propertyId)) {
        return prev.filter((id) => id !== propertyId);
      }
      if (prev.length >= 3) {
        return [...prev.slice(1), propertyId];
      }
      return [...prev, propertyId];
    });
  };

  const handleSend = async (overridePrompt) => {
    const promptText = (typeof overridePrompt === 'string' ? overridePrompt : message).trim();
    if (!promptText || loading) {
      return;
    }

    setError('');
    setMessages((prev) => [...prev, { role: 'user', text: promptText }]);
    if (typeof overridePrompt !== 'string') {
      setMessage('');
    }
    setLoading(true);

    try {
      const payload = {
        message: promptText,
        location: location.trim() || null,
        checkInDate: checkInDate || null,
        checkOutDate: checkOutDate || null,
        guests: guests ? parseInt(guests, 10) : null,
        maxBudget: maxBudget ? parseFloat(maxBudget) : null,
        amenities: selectedAmenities
      };
      const res = await aiAPI.chat(payload);
      const data = res.data;
      setMessages((prev) => [
        ...prev,
        {
          role: 'assistant',
          reply: data.reply,
          providerMode: data.providerMode,
          availabilityVerified: data.availabilityVerified,
          warnings: data.warnings || [],
          followUpQuestions: data.followUpQuestions || [],
          recommendations: data.recommendations || [],
          comparisons: data.comparisons || []
        }
      ]);
    } catch (err) {
      setError(err.customMessage || 'Unable to get AI recommendations right now.');
    } finally {
      setLoading(false);
    }
  };

  const handleCompareSelected = async () => {
    if (compareIds.length < 2 || loading) {
      return;
    }
    setError('');
    setLoading(true);
    try {
      const res = await aiAPI.compare({
        propertyIds: compareIds,
        checkInDate: checkInDate || null,
        checkOutDate: checkOutDate || null,
        guests: guests ? parseInt(guests, 10) : null
      });
      const data = res.data;
      setMessages((prev) => [
        ...prev,
        {
          role: 'assistant',
          reply: data.reply,
          providerMode: data.providerMode,
          availabilityVerified: data.availabilityVerified,
          warnings: data.warnings || [],
          followUpQuestions: [],
          recommendations: [],
          comparisons: data.comparisons || []
        }
      ]);
    } catch (err) {
      setError(err.customMessage || 'Property comparison failed.');
    } finally {
      setLoading(false);
    }
  };

  const handleSelectAndBook = (rec) => {
    setSelectedRoomForBooking({
      roomId: rec.roomId,
      propertyId: rec.propertyId,
      roomNumber: rec.roomNumber,
      roomType: rec.roomType,
      price: rec.pricePerNight,
      capacity: rec.capacity,
      availabilityStatus: rec.availabilityStatus
    });
    if (setAiPrefillDates) {
      setAiPrefillDates({
        checkIn: checkInDate || '',
        checkOut: checkOutDate || ''
      });
    }
    setActivePage('booking-modal');
  };

  if (!user) {
    return (
      <div className="card" style={{ maxWidth: '640px', margin: '2rem auto', textAlign: 'center', padding: '2.5rem' }}>
        <Sparkles size={40} style={{ color: 'var(--primary)', marginBottom: '1rem' }} />
        <h2>GrandStay AI Travel Assistant</h2>
        <p style={{ color: 'var(--text-secondary)', margin: '0.75rem 0 1.5rem' }}>
          Please sign in to chat with our AI Travel & Hotel Recommendation Assistant and verify live room availability.
        </p>
        <div style={{ display: 'flex', gap: '1rem', justifyContent: 'center' }}>
          <button className="btn btn-primary" onClick={() => setActivePage('login')}>Sign In</button>
          <button className="btn btn-outline" onClick={() => setActivePage('register')}>Create Account</button>
        </div>
      </div>
    );
  }

  return (
    <div style={{ maxWidth: '1100px', margin: '0 auto' }}>
      <div className="page-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
        <div>
          <h1 style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
            <Sparkles size={26} style={{ color: 'var(--primary)' }} />
            AI Travel & Hotel Recommendation Assistant
          </h1>
          <p style={{ color: 'var(--text-secondary)' }}>
            Grounded recommendations powered by live GrandStay property, room, and booking availability data.
          </p>
        </div>
      </div>

      {/* Structured Preference Filters */}
      <div className="card" style={{ marginBottom: '1.25rem', padding: '1.25rem' }}>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))', gap: '0.75rem' }}>
          <div>
            <label style={{ fontSize: '0.8rem', fontWeight: 600, display: 'flex', alignItems: 'center', gap: '0.35rem', marginBottom: '0.3rem' }}>
              <MapPin size={14} /> Location
            </label>
            <input
              type="text"
              className="form-control"
              placeholder="e.g. Goa, Mumbai"
              value={location}
              onChange={(e) => setLocation(e.target.value)}
            />
          </div>
          <div>
            <label style={{ fontSize: '0.8rem', fontWeight: 600, display: 'flex', alignItems: 'center', gap: '0.35rem', marginBottom: '0.3rem' }}>
              <Calendar size={14} /> Check-in
            </label>
            <input
              type="date"
              className="form-control"
              min={today}
              value={checkInDate}
              onChange={(e) => setCheckInDate(e.target.value)}
            />
          </div>
          <div>
            <label style={{ fontSize: '0.8rem', fontWeight: 600, display: 'flex', alignItems: 'center', gap: '0.35rem', marginBottom: '0.3rem' }}>
              <Calendar size={14} /> Check-out
            </label>
            <input
              type="date"
              className="form-control"
              min={checkInDate || today}
              value={checkOutDate}
              onChange={(e) => setCheckOutDate(e.target.value)}
            />
          </div>
          <div>
            <label style={{ fontSize: '0.8rem', fontWeight: 600, display: 'flex', alignItems: 'center', gap: '0.35rem', marginBottom: '0.3rem' }}>
              <Users size={14} /> Guests
            </label>
            <input
              type="number"
              min="1"
              className="form-control"
              placeholder="e.g. 2"
              value={guests}
              onChange={(e) => setGuests(e.target.value)}
            />
          </div>
          <div>
            <label style={{ fontSize: '0.8rem', fontWeight: 600, display: 'flex', alignItems: 'center', gap: '0.35rem', marginBottom: '0.3rem' }}>
              <DollarSign size={14} /> Max / Night
            </label>
            <input
              type="number"
              min="1"
              className="form-control"
              placeholder="e.g. 12000"
              value={maxBudget}
              onChange={(e) => setMaxBudget(e.target.value)}
            />
          </div>
        </div>

        <div style={{ marginTop: '0.85rem', display: 'flex', flexWrap: 'wrap', gap: '0.45rem', alignItems: 'center' }}>
          <span style={{ fontSize: '0.8rem', fontWeight: 600, color: 'var(--text-secondary)', marginRight: '0.25rem' }}>
            Amenities:
          </span>
          {AMENITY_CHIPS.map((amenity) => {
            const active = selectedAmenities.includes(amenity);
            return (
              <button
                key={amenity}
                type="button"
                onClick={() => toggleAmenity(amenity)}
                style={{
                  padding: '0.25rem 0.65rem',
                  borderRadius: '999px',
                  fontSize: '0.78rem',
                  border: active ? '1px solid var(--primary)' : '1px solid var(--border)',
                  background: active ? 'var(--primary)' : 'transparent',
                  color: active ? 'white' : 'var(--text-primary)',
                  cursor: 'pointer'
                }}
              >
                {amenity}
              </button>
            );
          })}
        </div>

        {properties.length >= 2 && (
          <div style={{ marginTop: '0.85rem', paddingTop: '0.75rem', borderTop: '1px solid var(--border)', display: 'flex', flexWrap: 'wrap', gap: '0.5rem', alignItems: 'center' }}>
            <span style={{ fontSize: '0.8rem', fontWeight: 600, color: 'var(--text-secondary)', display: 'flex', alignItems: 'center', gap: '0.3rem' }}>
              <Scale size={14} /> Compare (2-3):
            </span>
            {properties.slice(0, 8).map((p) => {
              const selected = compareIds.includes(p.propertyId);
              return (
                <button
                  key={p.propertyId}
                  type="button"
                  onClick={() => toggleCompareProperty(p.propertyId)}
                  style={{
                    padding: '0.22rem 0.6rem',
                    borderRadius: '6px',
                    fontSize: '0.78rem',
                    border: selected ? '1px solid #0f766e' : '1px solid var(--border)',
                    background: selected ? '#0f766e' : 'transparent',
                    color: selected ? 'white' : 'var(--text-primary)',
                    cursor: 'pointer'
                  }}
                >
                  {p.name}
                </button>
              );
            })}
            <button
              type="button"
              className="btn btn-outline"
              disabled={compareIds.length < 2 || loading}
              onClick={handleCompareSelected}
              style={{ padding: '0.25rem 0.75rem', fontSize: '0.8rem' }}
            >
              Compare Selected ({compareIds.length})
            </button>
          </div>
        )}
      </div>

      {/* Quick Example Prompts */}
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.5rem', marginBottom: '1rem' }}>
        {EXAMPLE_PROMPTS.map((prompt) => (
          <button
            key={prompt}
            type="button"
            onClick={() => handleSend(prompt)}
            disabled={loading}
            style={{
              padding: '0.4rem 0.75rem',
              borderRadius: '8px',
              border: '1px solid var(--border)',
              background: 'var(--surface)',
              fontSize: '0.82rem',
              cursor: 'pointer',
              color: 'var(--text-primary)'
            }}
          >
            {prompt}
          </button>
        ))}
      </div>

      {error && (
        <div className="alert alert-danger" style={{ marginBottom: '1rem' }}>
          {error}
        </div>
      )}

      {/* Conversation Thread */}
      <div className="card" style={{ padding: '1.25rem', marginBottom: '1rem', display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
        {messages.map((msg, idx) => (
          <div key={idx} style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
            {msg.role === 'user' ? (
              <div style={{ alignSelf: 'flex-end', maxWidth: '80%', background: 'var(--primary)', color: 'white', padding: '0.75rem 1rem', borderRadius: '12px 12px 2px 12px', display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                <User size={16} />
                <span>{msg.text}</span>
              </div>
            ) : (
              <div style={{ alignSelf: 'flex-start', width: '100%', background: 'var(--bg-secondary, #f8fafc)', padding: '1rem', borderRadius: '12px', border: '1px solid var(--border)' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.5rem', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <span style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', fontWeight: 600, color: 'var(--primary)' }}>
                    <Bot size={18} /> GrandStay AI Assistant
                  </span>
                  {msg.providerMode && (
                    <span style={{ fontSize: '0.72rem', padding: '0.15rem 0.5rem', borderRadius: '999px', background: '#e2e8f0', color: '#334155' }}>
                      {msg.providerMode === 'GEMINI' ? 'Gemini AI + Verified Catalog' : 'Verified Catalog Engine'}
                    </span>
                  )}
                </div>

                <p style={{ margin: 0, lineHeight: 1.55 }}>{msg.reply}</p>

                {msg.warnings && msg.warnings.length > 0 && (
                  <div style={{ marginTop: '0.75rem', padding: '0.6rem 0.85rem', borderRadius: '8px', background: '#fef3c7', color: '#92400e', fontSize: '0.85rem', display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                    <AlertTriangle size={16} />
                    <span>{msg.warnings.join(' ')}</span>
                  </div>
                )}

                {msg.recommendations && msg.recommendations.length > 0 && (
                  <div style={{ marginTop: '1rem', display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(290px, 1fr))', gap: '0.9rem' }}>
                    {msg.recommendations.map((rec) => (
                      <div key={rec.roomId} className="card" style={{ padding: '1rem', border: '1px solid var(--border)', display: 'flex', flexDirection: 'column', justifyContent: 'space-between', gap: '0.75rem' }}>
                        <div>
                          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: '0.5rem' }}>
                            <div>
                              <h4 style={{ margin: 0 }}>{rec.propertyName}</h4>
                              <div style={{ fontSize: '0.82rem', color: 'var(--text-secondary)', display: 'flex', alignItems: 'center', gap: '0.25rem' }}>
                                <MapPin size={13} /> {rec.location}
                              </div>
                            </div>
                            <span style={{ fontSize: '0.75rem', fontWeight: 700, padding: '0.2rem 0.5rem', borderRadius: '6px', background: '#dcfce7', color: '#166534' }}>
                              {rec.matchScore}% Match
                            </span>
                          </div>

                          <div style={{ marginTop: '0.65rem', fontSize: '0.9rem', fontWeight: 600 }}>
                            {rec.roomType} — Room #{rec.roomNumber}
                          </div>
                          <div style={{ fontSize: '0.84rem', color: 'var(--text-secondary)', marginTop: '0.2rem' }}>
                            Up to {rec.capacity} guest(s) • ₹{rec.pricePerNight}/night
                            {rec.nights > 1 && ` (Est. ₹${rec.estimatedTotalPrice} for ${rec.nights} nights)`}
                          </div>

                          {rec.matchedAmenities && rec.matchedAmenities.length > 0 && (
                            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.3rem', marginTop: '0.55rem' }}>
                              {rec.matchedAmenities.map((am) => (
                                <span key={am} style={{ fontSize: '0.72rem', padding: '0.15rem 0.45rem', borderRadius: '4px', background: '#eff6ff', color: '#1d4ed8' }}>
                                  {am}
                                </span>
                              ))}
                            </div>
                          )}

                          <div style={{ marginTop: '0.6rem', fontSize: '0.82rem', color: 'var(--text-secondary)' }}>
                            {rec.whyRecommended}
                          </div>
                        </div>

                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', paddingTop: '0.5rem', borderTop: '1px solid var(--border)' }}>
                          <span style={{ fontSize: '0.76rem', color: rec.availabilityVerified ? '#15803d' : '#b45309', display: 'flex', alignItems: 'center', gap: '0.25rem' }}>
                            <CheckCircle2 size={14} />
                            {rec.availabilityVerified ? 'Verified Available' : 'Check Dates at Booking'}
                          </span>
                          <button
                            type="button"
                            className="btn btn-primary"
                            style={{ padding: '0.4rem 0.8rem', fontSize: '0.84rem', display: 'flex', alignItems: 'center', gap: '0.35rem' }}
                            onClick={() => handleSelectAndBook(rec)}
                          >
                            Select & Book <ArrowRight size={14} />
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                )}

                {msg.comparisons && msg.comparisons.length > 0 && (
                  <div style={{ marginTop: '1rem', overflowX: 'auto' }}>
                    <h4 style={{ marginBottom: '0.5rem', display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
                      <Scale size={16} /> Property Comparison
                    </h4>
                    <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.86rem', background: 'white' }}>
                      <thead>
                        <tr style={{ background: '#f1f5f9', textAlign: 'left' }}>
                          <th style={{ padding: '0.6rem', border: '1px solid var(--border)' }}>Property</th>
                          <th style={{ padding: '0.6rem', border: '1px solid var(--border)' }}>Price Range</th>
                          <th style={{ padding: '0.6rem', border: '1px solid var(--border)' }}>Available Rooms</th>
                          <th style={{ padding: '0.6rem', border: '1px solid var(--border)' }}>Pros</th>
                          <th style={{ padding: '0.6rem', border: '1px solid var(--border)' }}>Cons</th>
                        </tr>
                      </thead>
                      <tbody>
                        {msg.comparisons.map((comp) => (
                          <tr key={comp.propertyId}>
                            <td style={{ padding: '0.6rem', border: '1px solid var(--border)' }}>
                              <strong>{comp.propertyName}</strong>
                              <div style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>{comp.location}</div>
                            </td>
                            <td style={{ padding: '0.6rem', border: '1px solid var(--border)' }}>
                              {comp.minPricePerNight != null
                                ? `₹${comp.minPricePerNight} - ₹${comp.maxPricePerNight}/night`
                                : 'N/A'}
                            </td>
                            <td style={{ padding: '0.6rem', border: '1px solid var(--border)' }}>
                              {comp.availableRoomCount} (Max {comp.maxRoomCapacity} guests)
                            </td>
                            <td style={{ padding: '0.6rem', border: '1px solid var(--border)' }}>
                              {(comp.pros || []).join('; ') || '—'}
                            </td>
                            <td style={{ padding: '0.6rem', border: '1px solid var(--border)' }}>
                              {(comp.cons || []).join('; ') || 'None noted'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}

                {msg.followUpQuestions && msg.followUpQuestions.length > 0 && (
                  <div style={{ marginTop: '0.85rem', fontSize: '0.84rem', color: 'var(--text-secondary)' }}>
                    <strong>To refine further:</strong> {msg.followUpQuestions.join(' ')}
                  </div>
                )}
              </div>
            )}
          </div>
        ))}
      </div>

      {/* Chat Input Bar */}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          handleSend();
        }}
        style={{ display: 'flex', gap: '0.75rem' }}
      >
        <input
          type="text"
          className="form-control"
          placeholder="Ask GrandStay AI (e.g. 'Beach resort in Goa under ₹12000 for 2 guests from 2026-12-10 to 2026-12-12')"
          value={message}
          maxLength={1000}
          onChange={(e) => setMessage(e.target.value)}
          disabled={loading}
        />
        <button type="submit" className="btn btn-primary" disabled={loading || !message.trim()} style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', minWidth: '110px', justifyContent: 'center' }}>
          {loading ? <Loader2 size={16} className="spin" /> : <Send size={16} />}
          {loading ? 'Thinking' : 'Ask AI'}
        </button>
      </form>
    </div>
  );
}
