import React, { useState } from 'react';
import { Modal, Form, Button, Spinner } from 'react-bootstrap';
import { createProduct } from '../api/productService';

const QuickAddProductModal = ({ show, onHide, onSuccess }) => {
    const [loading, setLoading] = useState(false);
    const [formData, setFormData] = useState({
        name: "",
        barcode: "",
        purchasePrice: ""
    });

    const handleSubmit = async (e) => {
        e.preventDefault();
        if (!formData.name.trim()) {
            alert("Məhsul adını daxil edin!");
            return;
        }

        setLoading(true);
        try {
            const payload = {
                name: formData.name,
                barcode: formData.barcode,
                stockQuantity: 0,
                purchasePrice: parseFloat(formData.purchasePrice) || 0,
                sellPrice: 0 
            };
            const response = await createProduct(payload);
            const newProduct = response.data || response;
            alert("Məhsul uğurla yaradıldı!");
            setFormData({ name: "", barcode: "", purchasePrice: "" });
            onSuccess(newProduct);
            onHide();
        } catch (error) {
            console.error("Məhsul yaradılarkən xəta:", error);
            alert("Xəta baş verdi! (Barkod təkrarlanır ola bilər)");
        } finally {
            setLoading(false);
        }
    };

    return (
        <Modal show={show} onHide={onHide} centered>
            <Modal.Header closeButton className="bg-success text-white">
                <Modal.Title>Yeni Məhsul Yaradılması</Modal.Title>
            </Modal.Header>
            <Modal.Body>
                <Form onSubmit={handleSubmit}>
                    <Form.Group className="mb-3">
                        <Form.Label>Ad</Form.Label>
                        <Form.Control 
                            value={formData.name} 
                            onChange={e => setFormData({...formData, name: e.target.value})} 
                            placeholder="Məs: Kafel 60x60"
                            autoFocus
                        />
                    </Form.Group>
                    <Form.Group className="mb-3">
                        <Form.Label>Barkod (Könüllü)</Form.Label>
                        <Form.Control 
                            value={formData.barcode} 
                            onChange={e => setFormData({...formData, barcode: e.target.value})}
                            placeholder="Skan edin və ya əllə yazın"
                        />
                    </Form.Group>
                    <Form.Group className="mb-3">
                        <Form.Label>Standart Alış Qiyməti (Könüllü)</Form.Label>
                        <Form.Control 
                            type="number"
                            step="0.01"
                            value={formData.purchasePrice} 
                            onChange={e => setFormData({...formData, purchasePrice: e.target.value})}
                            placeholder="Məs: 15.50"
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

export default QuickAddProductModal;
