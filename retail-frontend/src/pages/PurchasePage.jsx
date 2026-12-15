import React, { useEffect, useState } from 'react';
import { Container, Row, Col, Card, Form, Table, Button, Badge } from 'react-bootstrap';
import { FaSearch, FaTrash, FaShoppingCart, FaPlus, FaMinus, FaTruck, FaUserTie } from 'react-icons/fa';
import Select from 'react-select';

import { getAllProducts } from '../api/productService';
import { getAllCompanies } from '../api/companyService';
import { createPurchase } from '../api/purchaseService';
import { getUsersByStore } from '../api/userService';
import { getCurrentUser } from '../api/authService';
import { formatCurrency } from '../utils/currency';
import QuickAddCompanyModal from '../components/QuickAddCompanyModal';
import QuickAddProductModal from '../components/QuickAddProductModal';

const PurchasePage = () => {
    const user = getCurrentUser(); // Hazırki istifadəçi məlumatları

    // 💡 ROLE YOXLAMASI: Admin və ya Menecer varmı?
    const canManage = user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN' || false);

    // --- STATE-lər ---
    const [products, setProducts] = useState([]);
    const [filteredProducts, setFilteredProducts] = useState([]);
    const [companies, setCompanies] = useState([]);
    
    const [sellers, setSellers] = useState([]);
    const [selectedSellerId, setSelectedSellerId] = useState("");

    const [cart, setCart] = useState([]);
    const [searchTerm, setSearchTerm] = useState("");
    
    const [selectedCompany, setSelectedCompany] = useState("");
    
    // ✅ DƏYİŞİKLİK 1: Əgər Admin deyilsə, Default olaraq "CREDIT" (Nisyə) seçilsin.
    const [paymentType, setPaymentType] = useState(canManage ? "CASH" : "CREDIT"); 

    // ✅ Yeni Modal Stateləri
    const [showCompanyModal, setShowCompanyModal] = useState(false);
    const [showProductModal, setShowProductModal] = useState(false);

    // ✅ DƏYİŞİKLİK 2: Səhifə yüklənəndə əmin olaq ki, Admin olmayanlar "CASH" seçə bilməsin
    useEffect(() => {
        if (!canManage) {
            setPaymentType("CREDIT");
        }
    }, [canManage]);

    // Başlanğıcda yüklə
    useEffect(() => {
        loadData();
    }, []);

    const loadData = async () => {
        try {
            const prodData = await getAllProducts();
            setProducts(prodData);
            setFilteredProducts(prodData);

            const compData = await getAllCompanies();
            setCompanies(compData);

            if (user && (user.role === 'MANAGER' || user.role === 'ADMIN')) {
                const usersData = await getUsersByStore();
                setSellers(usersData);
            }

        } catch (error) {
            console.error("Məlumat yüklənmədi", error);
        }
    };

    const handleCompanyAdded = (newCompany) => {
        setCompanies([...companies, newCompany]);
        setSelectedCompany(newCompany.id.toString());
    };

    const handleProductAdded = (newProduct) => {
        setProducts([...products, newProduct]);
        setFilteredProducts([...products, newProduct]); // Axtarış üçün də əlavə edirik
        addToCart(newProduct); // Avtomatik səbətə də atırıq
    };

    // Axtarış
    useEffect(() => {
        const results = products.filter(p => 
            p.name.toLowerCase().includes(searchTerm.toLowerCase()) || 
            p.barcode.includes(searchTerm)
        );
        setFilteredProducts(results);
    }, [searchTerm, products]);

    // --- SƏBƏT MƏNTİQİ ---
    const addToCart = (product) => {
        const existingItem = cart.find(item => item.id === product.id);
        if (existingItem) return; 

        setCart([...cart, { 
            ...product, 
            quantity: 1, 
            buyPrice: product.purchasePrice || 0 
        }]);
    };

    const removeFromCart = (id) => {
        setCart(cart.filter(item => item.id !== id));
    };

    const updateItem = (id, field, value) => {
        setCart(cart.map(item => {
            if (item.id === id) {
                return { ...item, [field]: parseFloat(value) || 0 };
            }
            return item;
        }));
    };

    const calculateTotal = () => {
        return cart.reduce((total, item) => total + (item.buyPrice * item.quantity), 0);
    };

    // --- TƏSDİQLƏMƏ ---
    const handlePurchase = async () => {
        if (!selectedCompany) {
            alert("Zəhmət olmasa Şirkəti seçin!");
            return;
        }
        if (cart.length === 0) {
            alert("Səbət boşdur!");
            return;
        }

        const purchaseRequest = {
            companyId: parseInt(selectedCompany),
            paymentType: paymentType,
            sellerId: selectedSellerId ? parseInt(selectedSellerId) : null,
            items: cart.map(item => ({
                productId: item.id,
                quantity: parseInt(item.quantity),
                purchasePrice: parseFloat(item.buyPrice), 
                salePrice: null 
            }))
        };

        try {
            await createPurchase(purchaseRequest);
            alert("Mal Alışı uğurla edildi! Stok artdı. ✅");
            setCart([]);
            setSelectedSellerId(""); 
            setSelectedCompany("");
            loadData(); 
        } catch (error) {
            console.error(error);
            alert("Xəta baş verdi! (Backend loglarına baxın)");
        }
    };

    return (
        <Container fluid className="mt-3">
            <Row>
                {/* --- SOL TƏRƏF: MƏHSUL SEÇİMİ --- */}
                <Col md={6}>
                    <Card className="shadow-sm" style={{ height: '85vh' }}>
                        <Card.Header className="bg-success text-white">
                            <div className="d-flex align-items-center justify-content-between">
                                <div className="d-flex align-items-center flex-grow-1 me-2">
                                    <FaSearch className="me-2" />
                                    <Form.Control 
                                        type="text" 
                                        placeholder="Məhsul axtar..." 
                                        value={searchTerm}
                                        onChange={(e) => setSearchTerm(e.target.value)}
                                        className="border-0"
                                    />
                                </div>
                                <Button variant="light" size="sm" onClick={() => setShowProductModal(true)} className="d-flex align-items-center">
                                    <FaPlus className="text-success me-1" /> Yeni
                                </Button>
                            </div>
                        </Card.Header>
                        <Card.Body style={{ overflowY: 'auto' }}>
                            <Row>
                                {filteredProducts.map(product => (
                                    <Col xs={12} key={product.id} className="mb-2">
                                        <Card className="product-card shadow-sm" onClick={() => addToCart(product)} style={{cursor: 'pointer'}}>
                                            <Card.Body className="p-2 d-flex justify-content-between align-items-center">
                                                <div>
                                                    <strong>{product.name}</strong>
                                                    <div className="text-muted small">{product.barcode}</div>
                                                </div>
                                                <Badge bg="secondary">Stok: {product.stockQuantity}</Badge>
                                            </Card.Body>
                                        </Card>
                                    </Col>
                                ))}
                            </Row>
                        </Card.Body>
                    </Card>
                </Col>

                {/* --- SAĞ TƏRƏF: QAİMƏ (SƏBƏT) --- */}
                <Col md={6}>
                    <Card className="shadow-sm" style={{ height: '85vh' }}>
                        <Card.Header className="bg-dark text-white">
                            <FaTruck className="me-2"/> Mal Alışı (Qaimə)
                        </Card.Header>
                        <Card.Body className="d-flex flex-column">
                            
                            <Row className="mb-3 g-2">
                                {/* Şirkət Seçimi */}
                                <Col md={6}>
                                    <Form.Group>
                                        <Form.Label className="small text-muted mb-1">Təchizatçı Şirkət</Form.Label>
                                        <div className="d-flex gap-2">
                                            <div className="flex-grow-1">
                                                <Select
                                                    value={companies.filter(c => c.id.toString() === selectedCompany).map(c => ({ value: c.id.toString(), label: c.name }))[0] || null}
                                                    onChange={(option) => setSelectedCompany(option ? option.value : "")}
                                                    options={companies.map(c => ({ value: c.id.toString(), label: c.name }))}
                                                    placeholder="Axtar və ya seç..."
                                                    isClearable
                                                    menuPosition="fixed"
                                                    menuPortalTarget={document.body}
                                                    styles={{ menuPortal: base => ({ ...base, zIndex: 9999 }) }}
                                                />
                                            </div>
                                            <Button variant="outline-primary" onClick={() => setShowCompanyModal(true)}>
                                                <FaPlus />
                                            </Button>
                                        </div>
                                    </Form.Group>
                                </Col>

                                {/* ✅ DƏYİŞİKLİK 3: Ödəniş Növü (Müdür üçün Nağd gizlənir) */}
                                <Col md={6}>
                                    <Form.Label className="small text-muted mb-1">Ödəniş Növü</Form.Label>
                                    <div className="d-flex gap-2">
                                        {canManage && (
                                            <Button 
                                                variant={paymentType === 'CASH' ? 'success' : 'outline-secondary'} 
                                                onClick={() => setPaymentType('CASH')}
                                                className="w-50"
                                            >
                                                Nağd
                                            </Button>
                                        )}
                                        <Button 
                                            variant={paymentType === 'CREDIT' ? 'danger' : 'outline-secondary'} 
                                            onClick={() => setPaymentType('CREDIT')}
                                            // Əgər Admin deyilsə, Nisyə düyməsi tam eni tutsun (w-100)
                                            className={canManage ? "w-50" : "w-100"}
                                        >
                                            Nisyə
                                        </Button>
                                    </div>
                                </Col>

                                {/* SATICI SEÇİMİ (Yalnız Müdür və Admin üçün) */}
                                {user && (user.role === 'MANAGER' || user.role === 'ADMIN') && (
                                    <Col md={12} className="mt-2">
                                        <div className="p-2 bg-light border rounded">
                                            <Form.Group>
                                                <Form.Label className="small text-primary fw-bold mb-1">
                                                    <FaUserTie className="me-1"/> 
                                                    Mədaxil kimin adına yazılsın?
                                                </Form.Label>
                                                <Form.Select 
                                                    value={selectedSellerId} 
                                                    onChange={(e) => setSelectedSellerId(e.target.value)}
                                                    size="sm"
                                                >
                                                    <option value="">-- Öz adıma (Mən) --</option>
                                                    {sellers.map(s => (
                                                        <option key={s.id} value={s.id}>
                                                            {s.fullName || s.username} ({s.role})
                                                        </option>
                                                    ))}
                                                </Form.Select>
                                            </Form.Group>
                                        </div>
                                    </Col>
                                )}
                            </Row>

                            {/* Səbət Cədvəli */}
                            <div className="flex-grow-1" style={{ overflowY: 'auto' }}>
                                <Table striped bordered hover size="sm">
                                    <thead className="table-light sticky-top">
                                        <tr>
                                            <th>Ad</th>
                                            <th style={{width: '80px'}}>Say</th>
                                            <th style={{width: '100px'}}>Alış Qiyməti</th>
                                            <th>Cəm</th>
                                            <th></th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        {cart.map(item => (
                                            <tr key={item.id}>
                                                <td>{item.name}</td>
                                                <td>
                                                    <Form.Control 
                                                        type="number" size="sm" 
                                                        value={item.quantity} 
                                                        onChange={(e) => updateItem(item.id, 'quantity', e.target.value)}
                                                    />
                                                </td>
                                                <td>
                                                    <Form.Control 
                                                        type="number" size="sm" 
                                                        value={item.buyPrice} 
                                                        onChange={(e) => updateItem(item.id, 'buyPrice', e.target.value)}
                                                    />
                                                </td>
                                                <td>{formatCurrency(item.quantity * item.buyPrice)}</td>
                                                <td>
                                                    <Button variant="danger" size="sm" onClick={() => removeFromCart(item.id)}><FaTrash/></Button>
                                                </td>
                                            </tr>
                                        ))}
                                    </tbody>
                                </Table>
                            </div>

                            {/* Yekun */}
                            <div className="border-top pt-3 mt-2">
                                <div className="d-flex justify-content-between align-items-center">
                                    <h4>Yekun:</h4>
                                    <h2 className="text-primary">{formatCurrency(calculateTotal())}</h2>
                                </div>
                                <Button 
                                    variant="primary" size="lg" className="w-100 mt-2" 
                                    onClick={handlePurchase}
                                    disabled={cart.length === 0}
                                >
                                    TƏSDİQLƏ (Stoka Vur)
                                </Button>
                            </div>

                        </Card.Body>
                    </Card>
                </Col>
            </Row>

            <QuickAddCompanyModal 
                show={showCompanyModal} 
                onHide={() => setShowCompanyModal(false)}
                onSuccess={handleCompanyAdded}
            />

            <QuickAddProductModal 
                show={showProductModal} 
                onHide={() => setShowProductModal(false)}
                onSuccess={handleProductAdded}
            />

        </Container>
    );
};

export default PurchasePage;
