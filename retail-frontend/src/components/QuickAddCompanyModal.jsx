import React, { useState } from 'react';
import { Modal, Form, Button, Spinner } from 'react-bootstrap';
import { createCompany } from '../api/companyService';

const QuickAddCompanyModal = ({ show, onHide, onSuccess }) => {
    const [loading, setLoading] = useState(false);
    const [formData, setFormData] = useState({
        name: "",
        phone: "",
        description: ""
    });

    const handleSubmit = async (e) => {
        e.preventDefault();
        if (!formData.name.trim()) {
            alert("Şirkət adını daxil edin!");
            return;
        }

        setLoading(true);
        try {
            const payload = {
                name: formData.name,
                phone: formData.phone,
                description: formData.description,
                store: null // Backend handles it based on user's store automatically for managers/sellers
            };
            const response = await createCompany(payload);
            const newCompany = response.data || response; // Depend on axios setup
            alert("Şirkət uğurla yaradıldı!");
            setFormData({ name: "", phone: "", description: "" });
            onSuccess(newCompany);
            onHide();
        } catch (error) {
            console.error("Şirkət yaradılarkən xəta:", error);
            alert("Xəta baş verdi! (Backend loglarına baxın)");
        } finally {
            setLoading(false);
        }
    };

    return (
        <Modal show={show} onHide={onHide} centered>
            <Modal.Header closeButton className="bg-primary text-white">
                <Modal.Title>Yeni Şirkət (Təchizatçı)</Modal.Title>
            </Modal.Header>
            <Modal.Body>
                <Form onSubmit={handleSubmit}>
                    <Form.Group className="mb-3">
                        <Form.Label>Ad</Form.Label>
                        <Form.Control 
                            value={formData.name} 
                            onChange={e => setFormData({...formData, name: e.target.value})} 
                            placeholder="Məs: Kartaş MMC"
                            autoFocus
                        />
                    </Form.Group>
                    <Form.Group className="mb-3">
                        <Form.Label>Telefon</Form.Label>
                        <Form.Control 
                            value={formData.phone} 
                            onChange={e => setFormData({...formData, phone: e.target.value})}
                            placeholder="Məs: 050-123-45-67"
                        />
                    </Form.Group>
                    <Form.Group className="mb-3">
                        <Form.Label>Qeyd</Form.Label>
                        <Form.Control 
                            as="textarea"
                            rows={2}
                            value={formData.description} 
                            onChange={e => setFormData({...formData, description: e.target.value})}
                        />
                    </Form.Group>
                    <div className="d-flex justify-content-end gap-2 mt-4">
                        <Button variant="secondary" onClick={onHide}>Bağla</Button>
                        <Button variant="success" type="submit" disabled={loading}>
                            {loading ? <Spinner size="sm" /> : "Yadda Saxla"}
                        </Button>
                    </div>
                </Form>
            </Modal.Body>
        </Modal>
    );
};

export default QuickAddCompanyModal;
