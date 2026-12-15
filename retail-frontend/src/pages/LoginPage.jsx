import React, { useState } from 'react';
import { Container, Card, Form, Button, Alert } from 'react-bootstrap';
import { FaLock, FaUser } from 'react-icons/fa';
import { loginUser } from '../api/authService';
import { useNavigate } from 'react-router-dom';

const LoginPage = () => {
    const [username, setUsername] = useState("");
    const [password, setPassword] = useState("");
    const [error, setError] = useState("");
    const navigate = useNavigate();

    const handleLogin = async (e) => {
        e.preventDefault();
        setError("");

        try {
            await loginUser({ username, password });
            // Uğurlu olarsa ana səhifəyə at və səhifəni yenilə (Token otursun deyə)
            window.location.href = "/"; 
        } catch (err) {
            setError("İstifadəçi adı və ya şifrə yanlışdır!");
        }
    };

    return (
        <Container className="d-flex justify-content-center align-items-center" style={{ height: "100vh", backgroundColor: "#f4f6f9" }}>
            <Card className="shadow-lg p-4" style={{ width: "400px", borderRadius: "15px" }}>
                <Card.Body>
                    <div className="text-center mb-4">
                        <h2 className="fw-bold text-primary">Daxil Ol</h2>
                        <p className="text-muted">POS Sisteminə xoş gəlmisiniz</p>
                    </div>

                    {error && <Alert variant="danger">{error}</Alert>}

                    <Form onSubmit={handleLogin}>
                        <Form.Group className="mb-3">
                            <Form.Label>İstifadəçi Adı</Form.Label>
                            <div className="input-group">
                                <span className="input-group-text"><FaUser/></span>
                                <Form.Control 
                                    type="text" 
                                    placeholder="Məs: admin"
                                    value={username}
                                    onChange={(e) => setUsername(e.target.value)}
                                    autoFocus
                                />
                            </div>
                        </Form.Group>

                        <Form.Group className="mb-4">
                            <Form.Label>Şifrə</Form.Label>
                            <div className="input-group">
                                <span className="input-group-text"><FaLock/></span>
                                <Form.Control 
                                    type="password" 
                                    placeholder="******"
                                    value={password}
                                    onChange={(e) => setPassword(e.target.value)}
                                />
                            </div>
                        </Form.Group>

                        <Button variant="primary" type="submit" className="w-100 py-2 fw-bold shadow-sm">
                            SİSTEMƏ GİRİŞ
                        </Button>
                    </Form>
                </Card.Body>
                <Card.Footer className="text-center bg-white border-0 text-muted small">
                    <br/>
                    © 2024 Retail POS System
                </Card.Footer>
            </Card>
        </Container>
    );
};

export default LoginPage;