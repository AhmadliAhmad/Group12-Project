import React, { useState, useEffect } from 'react';
import { Modal, Button, Form } from 'react-bootstrap';
import { getAllCustomers } from '../api/customerService';
import { formatCurrency } from '../utils/currency';
import Select from 'react-select';

const PaymentModal = ({ show, onHide, totalAmount, onConfirm, initialCustomer }) => {
    const [customers, setCustomers] = useState([]);
    const [selectedCustomer, setSelectedCustomer] = useState("");
    const [paymentType, setPaymentType] = useState("CASH"); // CASH, CREDIT, BEH
    const [paidAmount, setPaidAmount] = useState(""); // Beh məbləği
    
    // ✅ YENİ: Qeyd (Description) üçün state
    const [description, setDescription] = useState(""); 

    useEffect(() => {
        if (show) {
            loadCustomers();
            setPaymentType("CASH");
            setPaidAmount("");
            setDescription(""); // Modal açılanda qeydi təmizləyirik
            setSelectedCustomer(initialCustomer || "");
        }
    }, [show, initialCustomer]);

    const loadCustomers = async () => {
        const data = await getAllCustomers();
        setCustomers(Array.isArray(data) ? data : (data.data || []));
    };

    const handleSubmit = () => {
        // Beh seçilibsə, məbləğ mütləq olmalıdır
        if (paymentType === "BEH" && (!paidAmount || parseFloat(paidAmount) <= 0)) {
            alert("Zəhmət olmasa Beh məbləğini daxil edin!");
            return;
        }

        // Nisyə və ya Beh seçilibsə, müştəri mütləq olmalıdır
        if ((paymentType === "CREDIT" || paymentType === "BEH") && !selectedCustomer) {
            alert("Nisyə və ya Beh üçün müştəri seçilməlidir!");
            return;
        }

        const saleData = {
            customerId: selectedCustomer,
            paymentType: paymentType === "BEH" ? null : paymentType, // Beh olanda tip null gedir, status RESERVED olur
            status: paymentType === "BEH" ? "RESERVED" : "COMPLETED",
            paidAmount: paymentType === "BEH" ? parseFloat(paidAmount) : null,
            
            // ✅ YENİ: Qeyd sahəsi bura əlavə edildi
            description: description 
        };

        onConfirm(saleData);
    };

    return (
        <Modal show={show} onHide={onHide} centered>
            <Modal.Header closeButton>
                <Modal.Title>Ödənişin Tamamlanması</Modal.Title>
            </Modal.Header>
            <Modal.Body>
                <h4 className="text-center text-primary mb-4">
                    Yekun Məbləğ: {formatCurrency(totalAmount)}
                </h4>

                <Form>
                    {/* Müştəri Seçimi */}
                    <Form.Group className="mb-3">
                        <Form.Label>Müştəri Seçin {paymentType === 'CASH' ? '(Könüllü)' : '(Məcburi)'}</Form.Label>
                        <Select
                            value={customers.filter(c => c.id.toString() === selectedCustomer).map(c => ({ value: c.id.toString(), label: `${c.fullName} (${c.phoneNumber || ''})` }))[0] || null}
                            onChange={(option) => setSelectedCustomer(option ? option.value : "")}
                            options={customers.map(c => ({ value: c.id.toString(), label: `${c.fullName} (${c.phoneNumber || ''})` }))}
                            placeholder="-- Müştəri Seçin --"
                            isClearable
                        />
                    </Form.Group>

                    {/* Ödəniş Növü */}
                    <Form.Group className="mb-3">
                        <Form.Label>Ödəniş Növü</Form.Label>
                        <div className="d-flex gap-2">
                            <Button 
                                variant={paymentType === "CASH" ? "success" : "outline-secondary"} 
                                onClick={() => setPaymentType("CASH")}
                                className="flex-fill"
                            >
                                💵 Nağd
                            </Button>
                            <Button 
                                variant={paymentType === "CREDIT" ? "warning" : "outline-secondary"} 
                                onClick={() => setPaymentType("CREDIT")}
                                className="flex-fill"
                            >
                                📒 Nisyə
                            </Button>
                            <Button 
                                variant={paymentType === "BEH" ? "info" : "outline-secondary"} 
                                onClick={() => setPaymentType("BEH")}
                                className="flex-fill"
                            >
                                📌 Beh (Rezerv)
                            </Button>
                        </div>
                    </Form.Group>

                    {/* Beh Məbləği (Yalnız BEH seçiləndə görünür) */}
                    {paymentType === "BEH" && (
                        <Form.Group className="mb-3 bg-light p-3 rounded border">
                            <Form.Label>Beh Məbləği (AZN)</Form.Label>
                            <Form.Control 
                                type="number" 
                                value={paidAmount} 
                                onChange={(e) => setPaidAmount(e.target.value)}
                                placeholder="Məsələn: 50"
                            />
                            <Form.Text className="text-muted">
                                Qalan borc: {formatCurrency(totalAmount - (parseFloat(paidAmount) || 0))}
                            </Form.Text>
                        </Form.Group>
                    )}

                    {/* ✅ YENİ: Qeyd (Description) Sahəsi */}
                    <Form.Group className="mb-3">
                        <Form.Label>Qeyd (İstəyə bağlı)</Form.Label>
                        <Form.Control 
                            as="textarea" 
                            rows={3}
                            placeholder="Məs: Müştəri malı sabah götürəcək, və ya endirim edildi..."
                            value={description}
                            onChange={(e) => setDescription(e.target.value)}
                        />
                    </Form.Group>

                </Form>
            </Modal.Body>
            <Modal.Footer>
                <Button variant="secondary" onClick={onHide}>Ləğv et</Button>
                <Button variant="primary" onClick={handleSubmit}>✅ Satışı Təsdiqlə</Button>
            </Modal.Footer>
        </Modal>
    );
};

export default PaymentModal;