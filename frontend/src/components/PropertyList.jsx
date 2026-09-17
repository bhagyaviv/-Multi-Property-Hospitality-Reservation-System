import React, { useState, useEffect } from 'react';
import { propertyAPI } from '../services/api';
import { Search, MapPin, Phone, Building2, ArrowRight } from 'lucide-react';

export default function PropertyList({ setActivePage, setSelectedPropertyId }) {
  const [properties, setProperties] = useState([]);
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);

  const fetchProperties = (keyword) => {
    setLoading(true);
    propertyAPI.getAll(keyword)
      .then((res) => setProperties(res.data))
      .catch((err) => console.error(err))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    fetchProperties('');
  }, []);

  const handleSearchSubmit = (e) => {
    e.preventDefault();
    fetchProperties(search);
  };

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.5rem', flexWrap: 'wrap', gap: '1rem' }}>
        <div>
          <h2 style={{ fontSize: '1.75rem', fontWeight: 700 }}>Featured Properties</h2>
          <p style={{ color: 'var(--text-muted)' }}>Explore our world-class hotels and resorts</p>
        </div>

        <form onSubmit={handleSearchSubmit} style={{ display: 'flex', gap: '0.5rem', maxWidth: '380px', width: '100%' }}>
          <input
            type="text"
            placeholder="Search by name or location..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <button type="submit" className="btn btn-primary">
            <Search size={16} />
          </button>
        </form>
      </div>

      {loading ? (
        <div style={{ textAlign: 'center', padding: '3rem', color: 'var(--text-muted)' }}>Loading properties...</div>
      ) : properties.length === 0 ? (
        <div className="card" style={{ padding: '3rem', textAlign: 'center' }}>
          <Building2 size={48} style={{ color: 'var(--text-light)', margin: '0 auto 1rem' }} />
          <h3>No properties found</h3>
          <p style={{ color: 'var(--text-muted)' }}>Try adjusting your search criteria or register a property in the Admin portal.</p>
        </div>
      ) : (
        <div className="card-grid">
          {properties.map((property) => (
            <div key={property.propertyId} className="card">
              <div style={{ height: '140px', background: 'linear-gradient(135deg, #3b82f6, #1d4ed8)', display: 'flex', alignItems: 'center', justifyContent: 'center', color: 'white' }}>
                <Building2 size={48} opacity={0.8} />
              </div>
              <div className="card-body">
                <h3 style={{ fontSize: '1.25rem', fontWeight: 700 }}>{property.name}</h3>
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', color: 'var(--text-muted)', fontSize: '0.88rem' }}>
                  <MapPin size={15} style={{ color: 'var(--primary)' }} />
                  <span>{property.location}</span>
                </div>
                <p style={{ color: 'var(--text-muted)', fontSize: '0.9rem', flex: 1, marginTop: '0.35rem' }}>
                  {property.description || 'Modern accommodations with full hospitality amenities.'}
                </p>
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', fontSize: '0.85rem', color: 'var(--text-muted)' }}>
                  <Phone size={14} />
                  <span>{property.contact}</span>
                </div>
              </div>
              <div className="card-footer">
                <button
                  className="btn btn-primary btn-sm"
                  style={{ width: '100%' }}
                  onClick={() => {
                    setSelectedPropertyId(property.propertyId);
                    setActivePage('property-details');
                  }}
                >
                  View Rooms & Book <ArrowRight size={14} />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
