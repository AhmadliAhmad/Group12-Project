import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom'; // Yönləndirmə üçün
import { Container, Row, Col, Card, Form, Table, Button, Badge, Spinner } from 'react-bootstrap';
import { FaSearch, FaTrash, FaShoppingCart, FaSave, FaCheckCircle, FaPlus } from 'react-icons/fa';
import Select from 'react-select';

// API
import { getAllProducts } from '../api/productService';
import { getAllCustomers } from '../api/customerService';
import { createSale } from '../api/saleService';
import { getCurrentUser } from '../api/authService'; // ✅ Rol yoxlamaq üçün

// Utils & Components
import { formatCurrency } from '../utils/currency';
import PaymentModal from '../components/PaymentModal';
import QuickAddProductModal from '../components/QuickAddProductModal';

const POSPage = () => {
    const navigate = useNavigate();
    const user = getCurrentUser();

    // --- SECURITY CHECK (YALNIZ SELLER) ---
    useEffect(() => {
        if (!user || user.role !== 'SELLER') {
            alert("Bu səhifəyə giriş icazəniz yoxdur! Yalnız Satıcılar satış edə bilər.");
            navigate('/dashboard'); // və ya '/'
        }
    }, [user, navigate]);

    // --- STATES ---
    const [loading, setLoading] = useState(true);
    const [products, setProducts] = useState([]);
    const [filteredProducts, setFilteredProducts] = useState([]);
    const [customers, setCustomers] = useState([]);
    
    // Cart & Search
    const [cart, setCart] = useState([]);
    const [searchTerm, setSearchTerm] = useState("");
    const [note, setNote] = useState("");
    const [invoiceCode, setInvoiceCode] = useState(""); // ✅ YENİ: Qaimə Kodu
    
    // Data & Modal
    const [showPaymentModal, setShowPaymentModal] = useState(false);
    const [showProductModal, setShowProductModal] = useState(false);
    const [selectedCustomer, setSelectedCustomer] = useState("");

    // --- LOAD DATA ---
    useEffect(() => {
        // Əgər seller deyilsə, data yükləməyə ehtiyac yoxdur (onsuz da redirect olacaq)
        if (user && user.role === 'SELLER') {
            loadData();
        }
    }, []);

    const loadData = async () => {
        setLoading(true);
        try {
            const [prodData, custData] = await Promise.all([
                getAllProducts(),
                getAllCustomers()
            ]);

            // Array yoxlanışı (API-dən asılı olaraq)
            setProducts(Array.isArray(prodData) ? prodData : (prodData.data || []));
            setFilteredProducts(Array.isArray(prodData) ? prodData : (prodData.data || []));
            setCustomers(Array.isArray(custData) ? custData : (custData.data || []));
        } catch (e) {
            console.error(e);
            alert("Məlumatları yükləmək mümkün olmadı.");
        } finally {
            setLoading(false);
        }
    };

    const handleProductAdded = (newProduct) => {
        setProducts([...products, newProduct]);
        setFilteredProducts([...products, newProduct]);
        addToCart(newProduct);
    };

    // --- SEARCH ---
    useEffect(() => {
        const term = searchTerm.toLowerCase();
        const results = products.filter(p => 
            p.name.toLowerCase().includes(term) || 
            (p.barcode && p.barcode.includes(term))
        );
        setFilteredProducts(results);
    }, [searchTerm, products]);

    // --- CART ACTIONS ---
    const addToCart = (product) => {
        const existing = cart.find(c => c.id === product.id);
        if (existing) return;

        setCart([...cart, {
            ...product,
            quantity: 1,
            manualPrice: "" // Satıcı əllə yazsın
        }]);
    };

    const updateCartItem = (id, field, value) => {
        setCart(cart.map(item => item.id === id ? { ...item, [field]: value } : item));
    };

    const removeFromCart = (id) => setCart(cart.filter(c => c.id !== id));

    const calculateTotal = () => {
        return cart.reduce((total, item) => {
            const price = parseFloat(item.manualPrice) || 0;
            const qty = parseFloat(item.quantity) || 0;
            return total + (price * qty);
        }, 0);
    };

    // --- SALE ACTIONS ---

    // 1. Modal Aç (Tam Satış Üçün)
    const handleOpenPayment = () => {
        if (cart.length === 0) return alert("Səbət boşdur!");
        
        if (!invoiceCode || !/^[0-9]+$/.test(invoiceCode)) {
            return alert("Qaimə kodu məcburidir və yalnız rəqəmlərdən ibarət olmalıdır!");
        }

        const missingPrice = cart.find(c => !c.manualPrice || parseFloat(c.manualPrice) <= 0);
        if (missingPrice) return alert(`"${missingPrice.name}" üçün qiymət yazılmayıb!`);
        
        setShowPaymentModal(true);
    };

    // 2. Birbaşa Beh (Rezerv) - Modalsız
    const handleDirectReserve = async () => {
        if (cart.length === 0) return alert("Səbət boşdur!");
        if (!selectedCustomer) return alert("Beh (Rezerv) etmək üçün mütləq müştəri seçilməlidir!");
        
        if (!invoiceCode || !/^[0-9]+$/.test(invoiceCode)) {
            return alert("Qaimə kodu məcburidir və yalnız rəqəmlərdən ibarət olmalıdır!");
        }

        const missingPrice = cart.find(c => !c.manualPrice || parseFloat(c.manualPrice) <= 0);
        if (missingPrice) return alert(`"${missingPrice.name}" üçün qiymət yazılmayıb!`);

        if (!window.confirm("Bu satışı 0 AZN ödənişlə REZERV etmək istədiyinizə əminsiniz?")) return;

        const saleData = {
            customerId: selectedCustomer,
            status: 'RESERVED',
            paymentType: 'CASH', 
            paidAmount: 0, // ✅ AVTOMATİK 0
            description: note,
            invoiceCode: invoiceCode, // ✅ Qaimə kodu əlavə edildi
            items: cart.map(item => ({
                productId: item.id,
                quantity: parseFloat(item.quantity),
                manualPrice: parseFloat(item.manualPrice)
            }))
        };

        try {
            await createSale(saleData);
            alert("Satış Rezerv olaraq saxlanıldı! (Ödəniş qəbul edilmədi) ✅");
            resetForm();
        } catch (error) {
            console.error(error);
            alert(error.response?.data?.message || "Xəta baş verdi!");
        }
    };

    // 3. Modaldan gələn Tam Satış Təsdiqi
    const handleSaleConfirm = async (paymentDetails) => {
        const saleData = {
            customerId: paymentDetails.customerId || selectedCustomer || null,
            status: paymentDetails.status,
            paymentType: paymentDetails.paymentType,
            paidAmount: paymentDetails.paidAmount || 0,
            description: paymentDetails.description || note, 
            invoiceCode: invoiceCode, // ✅ Qaimə kodu əlavə edildi
            items: cart.map(item => ({
                productId: item.id,
                quantity: parseFloat(item.quantity),
                manualPrice: parseFloat(item.manualPrice)
            }))
        };

        try {
            await createSale(saleData);
            alert("Satış uğurla tamamlandı! ✅");
            setShowPaymentModal(false);
            resetForm();
        } catch (error) {
            console.error(error);
            alert(error.response?.data?.message || "Xəta baş verdi!");
        }
    };

    const resetForm = () => {
        setCart([]);
        setSelectedCustomer("");
        setNote("");
        setInvoiceCode(""); // Form sıfırlananda kodu da təmizlə
        setSearchTerm("");
        loadData(); // Stokları yenilə
    };

    // Əgər user Seller deyilsə, heç nə göstərmə (Redirect işə düşənə qədər)
    if (!user || user.role !== 'SELLER') return null;

    return (
        <Container fluid className="mt-3">
            <Row>
                {/* SOL: MƏHSULLAR SİYAHISI */}
                <Col md={5}>
                    <Card style={{height: '85vh'}} className="shadow-sm">
                        <Card.Header className="bg-primary text-white p-2">
                            <div className="d-flex align-items-center justify-content-between">
                                <div className="d-flex align-items-center flex-grow-1 me-2">
                                    <FaSearch className="me-2"/>
                                    <Form.Control 
                                        placeholder="Barkod və ya Ad axtar..." 
                                        value={searchTerm}
                                        onChange={e => setSearchTerm(e.target.value)}
                                        autoFocus
                                    />
                                </div>
                                <Button variant="light" size="sm" onClick={() => setShowProductModal(true)} className="d-flex align-items-center">
                                    <FaPlus className="text-primary me-1" /> Yeni
                                </Button>
                            </div>
                        </Card.Header>
                        <Card.Body style={{overflowY: 'auto'}}>
                            {loading ? (
                                <div className="text-center mt-5"><Spinner animation="border"/></div>
                            ) : (
                                <Row>
                                    {filteredProducts.map(p => (
                                        <Col xs={12} key={p.id} className="mb-2">
                                            <Card onClick={() => addToCart(p)} style={{cursor: 'pointer'}} className="border-0 shadow-sm hover-card">
                                                <Card.Body className="p-2 d-flex justify-content-between align-items-center">
                                                    <div>
                                                        <div className="fw-bold">{p.name}</div>
                                                        <small className="text-muted">{p.barcode}</small>
                                                    </div>
                                                    <div className="text-end">
                                                        <Badge bg={p.stockQuantity > 0 ? "success" : "danger"} className="me-1">
                                                            Stok: {p.stockQuantity}
                                                        </Badge>
                                                        <Badge bg="secondary">
                                                            Maya: {formatCurrency(p.lastBuyPrice)}
                                                        </Badge>
                                                    </div>
                                                </Card.Body>
                                            </Card>
                                        </Col>
                                    ))}
                                </Row>
                            )}
                        </Card.Body>
                    </Card>
                </Col>

                {/* SAĞ: SƏBƏT VƏ ƏMƏLİYYATLAR */}
                <Col md={7}>
                    <Card style={{height: '85vh'}} className="shadow-sm">
                        <Card.Header className="bg-dark text-white d-flex justify-content-between align-items-center">
                            <h5 className="m-0"><FaShoppingCart/> Satış Çeki</h5>
                            <h3 className="m-0 text-warning">{formatCurrency(calculateTotal())}</h3>
                        </Card.Header>
                        <Card.Body className="d-flex flex-column p-0">
                            
                            {/* Seçimlər */}
                            <div className="p-2 border-bottom bg-light">
                                <Row className="g-2">
                                    <Col md={6}>
                                        <Select
                                            value={customers.filter(c => c.id.toString() === selectedCustomer).map(c => ({ value: c.id.toString(), label: c.fullName }))[0] || null}
                                            onChange={(option) => setSelectedCustomer(option ? option.value : "")}
                                            options={customers.map(c => ({ value: c.id.toString(), label: c.fullName }))}
                                            placeholder="-- Müştəri Seç (Könüllü) --"
                                            isClearable
                                            menuPosition="fixed"
                                            menuPortalTarget={document.body}
                                            styles={{ menuPortal: base => ({ ...base, zIndex: 9999 }) }}
                                        />
                                    </Col>
                                    <Col md={6}>
                                        <Form.Control 
                                            placeholder="Qaimə Kodu (Yalnız rəqəm)*" 
                                            value={invoiceCode}
                                            onChange={e => setInvoiceCode(e.target.value.replace(/[^0-9]/g, ''))} 
                                            className="fw-bold border-primary"
                                        />
                                    </Col>
                                    <Col md={12}>
                                        <Form.Control 
                                            placeholder="Qeyd əlavə et..." 
                                            value={note}
                                            onChange={e => setNote(e.target.value)}
                                        />
                                    </Col>
                                </Row>
                            </div>

                            {/* Cədvəl */}
                            <div className="flex-grow-1" style={{overflowY: 'auto'}}>
                                <Table striped hover size="sm" className="mb-0">
                                    <thead className="sticky-top bg-white">
                                        <tr>
                                            <th>Mal</th>
                                            <th width="80">Say</th>
                                            <th width="100">Qiymət</th>
                                            <th width="100">Cəm</th>
                                            <th width="40"></th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        {cart.map(item => (
                                            <tr key={item.id}>
                                                <td>{item.name}</td>
                                                <td>
                                                    <Form.Control type="number" size="sm" value={item.quantity}
                                                        onChange={e => updateCartItem(item.id, 'quantity', e.target.value)}
                                                    />
                                                </td>
                                                <td>
                                                    <Form.Control type="number" size="sm" placeholder="0.00"
                                                        className="fw-bold text-primary"
                                                        value={item.manualPrice}
                                                        onChange={e => updateCartItem(item.id, 'manualPrice', e.target.value)}
                                                    />
                                                </td>
                                                <td className="align-middle fw-bold">{formatCurrency((item.manualPrice||0) * item.quantity)}</td>
                                                <td>
                                                    <Button variant="danger" size="sm" onClick={() => removeFromCart(item.id)}><FaTrash/></Button>
                                                </td>
                                            </tr>
                                        ))}
                                    </tbody>
                                </Table>
                            </div>

                            {/* Düymələr */}
                            <div className="p-3 border-top">
                                <Row className="g-2">
                                    {/* BEH DÜYMƏSİ */}
                                    <Col md={6}>
                                        <Button variant="warning" size="lg" className="w-100 fw-bold" onClick={handleDirectReserve}>
                                            <FaSave className="me-2"/> Beh / Rezerv (0 Ödəniş)
                                        </Button>
                                    </Col>
                                    
                                    {/* TAM SATIŞ DÜYMƏSİ */}
                                    <Col md={6}>
                                        <Button variant="success" size="lg" className="w-100 fw-bold" onClick={handleOpenPayment}>
                                            <FaCheckCircle className="me-2"/> Satışı Tamamla
                                        </Button>
                                    </Col>
                                </Row>
                            </div>
                        </Card.Body>
                    </Card>
                </Col>
            </Row>

            <PaymentModal 
                show={showPaymentModal} 
                onHide={() => setShowPaymentModal(false)}
                totalAmount={calculateTotal()}
                onConfirm={handleSaleConfirm}
                initialCustomer={selectedCustomer} // Müştərini modala ötürürük
            />

            <QuickAddProductModal 
                show={showProductModal} 
                onHide={() => setShowProductModal(false)}
                onSuccess={handleProductAdded}
            />

        </Container>
    );
};

export default POSPage;