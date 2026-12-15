import React from 'react';
import { useParams } from 'react-router-dom';
import { Container } from 'react-bootstrap';

const CustomerDetailPage = () => {
    const { id } = useParams();
    return (
        <Container className="mt-4">
            <h2>Müştəri Profili</h2>
            <p>Müştəri ID: {id}</p>
        </Container>
    );
};

export default CustomerDetailPage;