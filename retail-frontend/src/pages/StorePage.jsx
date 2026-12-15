import React, { useState, useEffect } from 'react';
import { Container, Table, Button, Form, Modal, Spinner } from 'react-bootstrap';
import { FaStore, FaPlus, FaEdit, FaTrash, FaMapMarkerAlt, FaPhone } from 'react-icons/fa';
// updateStore və deleteStore funksiyalarını da import etməlisiniz
import { getAllStores, createStore, updateStore, deleteStore } from '../api/storeService';

const StorePage = () => {
    const [stores, setStores] = useState([]);
    const [loading, setLoading] = useState(true);

    // Modal və Form state-ləri
    const [showModal, setShowModal] = useState(false);
    const [editingId, setEditingId] = useState(null); // Hansı ID-ni düzəldirik? (Null olsa yeni yaradiriq)
    const [formData, setFormData] = useState({ name: "", address: "", phone: "" });

    useEffect(() => {
        loadStores();
    }, []);

    const loadStores = async () => {
        setLoading(true);
        try {
            const data = await getAllStores();
            // Backend-dən gələn datanın formatını yoxlayırıq (array yoxsa obyekt)
            setStores(Array.isArray(data) ? data : (data.data || []));
        } catch (error) {
            console.error("Mağazalar yüklənmədi", error);
        } finally {
            setLoading(false);
        }
    };

    // Modal Açmaq (Yaratmaq və ya Düzəltmək üçün)
    const handleOpenModal = (store = null) => {
        if (store) {
            // DÜZƏLİŞ REJİMİ: Mövcud məlumatları formaya doldururuq
            setEditingId(store.id);
            setFormData({ 
                name: store.name, 
                address: store.address || "", 
                phone: store.phone || "" 
            });
        } else {
            // YENİ YARATMAQ REJİMİ: Formanı təmizləyirik
            setEditingId(null);
            setFormData({ name: "", address: "", phone: "" });
        }
        setShowModal(true);
    };

    // Yadda Saxla (Həm Create, Həm Update)
    const handleSave = async () => {
        if (!formData.name) return alert("Filial adı mütləqdir!");

        try {
            if (editingId) {
                // Əgər ID varsa -> YENİLƏ (UPDATE)
                await updateStore(editingId, formData);
                alert("Filial məlumatları yeniləndi! ✅");
            } else {
                // Əgər ID yoxdursa -> YARAT (CREATE)
                await createStore(formData);
                alert("Yeni filial yaradıldı! 🏪");
            }
            setShowModal(false);
            loadStores(); // Siyahını yenilə
        } catch (error) {
            console.error(error);
            alert("Xəta baş verdi! (Ad təkrarlanır və ya server xətası)");
        }
    };

    // Silmək (DELETE)
    const handleDelete = async (id) => {
        if (window.confirm("Bu filialı silmək istədiyinizə əminsiniz? \nDiqqət: İçində mal varsa silinməyə bilər.")) {
            try {
                await deleteStore(id);
                loadStores();
            } catch (error) {
                alert("Silmək mümkün olmadı. (Filiala bağlı satışlar ola bilər)");
            }
        }
    };

    return (
        <Container className="mt-4">
            <div className="d-flex justify-content-between align-items-center mb-4">
                <h3 className="text-primary"><FaStore className="me-2"/> Filiallar və Ambarlar</h3>
                <Button variant="success" onClick={() => handleOpenModal(null)}>
                    <FaPlus className="me-2"/> Yeni Filial
                </Button>
            </div>

            {loading ? (
                <div className="text-center"><Spinner animation="border" variant="primary"/></div>
            ) : (
                <Table striped bordered hover className="align-middle shadow-sm bg-white">
                    <thead className="bg-light">
                        <tr>
                            <th>#</th>
                            <th>Filial Adı</th>
                            <th>Ünvan</th>
                            <th>Telefon</th>
                            <th className="text-center" style={{width: '150px'}}>Əməliyyatlar</th>
                        </tr>
                    </thead>
                    <tbody>
                        {stores.length > 0 ? stores.map((store, index) => (
                            <tr key={store.id}>
                                <td>{index + 1}</td>
                                <td className="fw-bold">{store.name}</td>
                                <td>
                                    {store.address ? <><FaMapMarkerAlt className="text-muted me-1"/>{store.address}</> : "-"}
                                </td>
                                <td>
                                    {store.phone ? <><FaPhone className="text-muted me-1"/>{store.phone}</> : "-"}
                                </td>
                                <td className="text-center">
                                    {/* EDIT BUTTON */}
                                    <Button 
                                        variant="outline-primary" 
                                        size="sm" 
                                        className="me-2" 
                                        onClick={() => handleOpenModal(store)}
                                    >
                                        <FaEdit />
                                    </Button>

                                    {/* DELETE BUTTON */}
                                    <Button 
                                        variant="outline-danger" 
                                        size="sm" 
                                        onClick={() => handleDelete(store.id)}
                                    >
                                        <FaTrash />
                                    </Button>
                                </td>
                            </tr>
                        )) : (
                            <tr><td colSpan="5" className="text-center py-4">Məlumat yoxdur</td></tr>
                        )}
                    </tbody>
                </Table>
            )}

            {/* --- MODAL (POPUP) --- */}
            <Modal show={showModal} onHide={() => setShowModal(false)} centered>
                <Modal.Header closeButton>
                    <Modal.Title>{editingId ? "Filialı Düzəlt" : "Yeni Filial Yarat"}</Modal.Title>
                </Modal.Header>
                <Modal.Body>
                    <Form>
                        <Form.Group className="mb-3">
                            <Form.Label>Filial Adı</Form.Label>
                            <Form.Control 
                                placeholder="Məs: Gənclik Mall" 
                                value={formData.name}
                                onChange={e => setFormData({...formData, name: e.target.value})}
                                autoFocus
                            />
                        </Form.Group>
                        <Form.Group className="mb-3">
                            <Form.Label>Ünvan</Form.Label>
                            <Form.Control 
                                placeholder="Məs: Fətəli Xan Xoyski küç." 
                                value={formData.address}
                                onChange={e => setFormData({...formData, address: e.target.value})}
                            />
                        </Form.Group>
                        <Form.Group className="mb-3">
                            <Form.Label>Telefon</Form.Label>
                            <Form.Control 
                                placeholder="Məs: 050-123-45-67" 
                                value={formData.phone}
                                onChange={e => setFormData({...formData, phone: e.target.value})}
                            />
                        </Form.Group>
                    </Form>
                </Modal.Body>
                <Modal.Footer>
                    <Button variant="secondary" onClick={() => setShowModal(false)}>Bağla</Button>
                    <Button variant="primary" onClick={handleSave}>
                        {editingId ? "Yadda Saxla" : "Yarat"}
                    </Button>
                </Modal.Footer>
            </Modal>
        </Container>
    );
};

export default StorePage;