import React, { useEffect, useState } from 'react';
import { Container, Table, Button, Modal, Form, Badge, Spinner } from 'react-bootstrap';
import { FaUserPlus, FaTrash, FaUsers, FaStore, FaEdit, FaKey, FaUserTie } from 'react-icons/fa';

// ✅ changeUserPassword metodunu import edirik
import { getAllUsers, deleteUser, registerUser, updateUser, changeUserPassword } from '../api/userService';
import { getAllStores } from '../api/storeService';
import { getCurrentUser } from '../api/authService';

const UserPage = () => {
    const currentUser = getCurrentUser(); // Admin yoxsa Satıcı olduğunu bilmək üçün
    const isSuperAdmin = currentUser && (currentUser.role === 'ADMIN' || currentUser.role === 'ROLE_ADMIN');
    const canManage = currentUser && (currentUser.role === 'ADMIN' || currentUser.role === 'ROLE_ADMIN' || false);

    const [users, setUsers] = useState([]);
    const [stores, setStores] = useState([]);
    const [loading, setLoading] = useState(true);
    
    // --- MAIN MODAL (CREATE / EDIT) ---
    const [showModal, setShowModal] = useState(false);
    const [editingId, setEditingId] = useState(null); 
    const [formData, setFormData] = useState({
        fullName: "",
        username: "",
        password: "",
        role: "SELLER",
        storeId: "",
        managedStoreIds: []
    });

    // --- ✅ YENİ: PASSWORD CHANGE MODAL STATE ---
    const [showPasswordModal, setShowPasswordModal] = useState(false);
    const [passwordUser, setPasswordUser] = useState(null); // Şifrəsi dəyişdiriləcək user
    const [newUserPassword, setNewUserPassword] = useState("");

    useEffect(() => {
        loadData();
    }, []);

    const loadData = async () => {
        setLoading(true);
        try {
            const usersData = await getAllUsers();
            setUsers(Array.isArray(usersData) ? usersData : (usersData.data || []));
            
            if (isSuperAdmin) {
                const storesData = await getAllStores();
                if (Array.isArray(storesData)) setStores(storesData);
                else if (storesData?.data) setStores(storesData.data);
            }
        } catch (error) {
            console.error("Məlumat xətası:", error);
        } finally {
            setLoading(false);
        }
    };

    // --- MAIN MODAL HANDLERS ---
    const handleOpenModal = (user = null) => {
        if (user) {
            setEditingId(user.id);
            setFormData({
                fullName: user.fullName,
                username: user.username,
                password: "", 
                role: user.role,
                storeId: user.store ? user.store.id : "",
                managedStoreIds: user.managedStores ? user.managedStores.map(s => s.id) : []
            });
        } else {
            setEditingId(null);
            setFormData({ 
                fullName: "", 
                username: "", 
                password: "", 
                role: "SELLER", 
                storeId: "",
                managedStoreIds: []
            });
        }
        setShowModal(true);
    };

    const handleSave = async () => {
        if (!formData.username || !formData.fullName) {
            alert("Ad və İstifadəçi adı mütləqdir!");
            return;
        }

        let mainStore = formData.storeId ? { id: formData.storeId } : null;
        if (formData.role === 'MANAGER' && formData.managedStoreIds && formData.managedStoreIds.length > 0) {
            mainStore = { id: formData.managedStoreIds[0] };
        }

        const payload = {
            fullName: formData.fullName,
            username: formData.username,
            role: formData.role,
            store: mainStore,
            managedStores: formData.role === 'MANAGER' ? formData.managedStoreIds.map(id => ({ id })) : []
        };

        if (editingId) {
            // Edit zamanı əsas modalda şifrə yazılıbsa, onu da göndər
            if (formData.password) payload.password = formData.password;
        } else {
            if (!formData.password) return alert("Yeni işçi üçün şifrə mütləqdir!");
            payload.password = formData.password;
        }

        try {
            if (editingId) {
                await updateUser(editingId, payload);
                alert("İşçi məlumatları yeniləndi! ✅");
            } else {
                await registerUser(payload);
                alert("İşçi uğurla yaradıldı! ✅");
            }
            setShowModal(false);
            loadData(); 
        } catch (error) {
            console.error(error);
            const msg = error.response?.data || error.message || "Xəta baş verdi";
            alert("Xəta: " + msg);
        }
    };

    const handleDelete = async (id) => {
        if (window.confirm("Bu işçini silmək istədiyinizə əminsiniz?")) {
            try {
                await deleteUser(id);
                loadData();
            } catch (error) {
                alert("Silmək mümkün olmadı.");
            }
        }
    };

    // --- ✅ YENİ: PASSWORD CHANGE HANDLERS ---
    const handleOpenPasswordModal = (user) => {
        setPasswordUser(user);
        setNewUserPassword("");
        setShowPasswordModal(true);
    };

    const handlePasswordSave = async () => {
        if (!newUserPassword || newUserPassword.length < 4) {
            alert("Yeni şifrə ən azı 4 simvol olmalıdır!");
            return;
        }
        try {
            await changeUserPassword(passwordUser.id, newUserPassword);
            alert(`"${passwordUser.fullName}" istifadəçisinin şifrəsi uğurla dəyişdirildi! ✅`);
            setShowPasswordModal(false);
        } catch (error) {
            console.error(error);
            alert("Şifrəni dəyişmək mümkün olmadı. Xəta baş verdi.");
        }
    };

    return (
        <Container className="mt-4">
            <div className="d-flex justify-content-between align-items-center mb-4">
                <h2 className="text-primary"><FaUsers className="me-2"/> İşçilər (Personal)</h2>
                {canManage && (
                    <Button variant="success" onClick={() => handleOpenModal(null)}>
                        <FaUserPlus className="me-2"/> Yeni İşçi
                    </Button>
                )}
            </div>

            {loading ? (
                <div className="text-center py-5"><Spinner animation="border" variant="primary"/></div>
            ) : (
                <Table striped bordered hover responsive className="shadow-sm align-middle bg-white">
                    <thead className="bg-light">
                        <tr>
                            <th>#</th>
                            <th>Ad Soyad</th>
                            <th>Login</th>
                            <th>Rol</th>
                            <th>Filial</th>
                            <th className="text-center">Əməliyyatlar</th>
                        </tr>
                    </thead>
                    <tbody>
                        {users.length > 0 ? (
                            users.map((user, index) => (
                                <tr key={user.id}>
                                    <td>{index + 1}</td>
                                    <td className="fw-bold">
                                        <FaUserTie className="me-2 text-secondary"/>
                                        {user.fullName}
                                    </td>
                                    <td>{user.username}</td>
                                    <td>
                                        {user.role === 'ADMIN' && <Badge bg="danger">ADMIN</Badge>}
                                        {user.role === 'MUDUR' && <Badge bg="warning" text="dark">MÜDİR</Badge>}
                                        {user.role === 'SELLER' && <Badge bg="info" text="dark">SATICI</Badge>}
                                        {user.role === 'MANAGER' && <Badge bg="primary">MENECER</Badge>}
                                    </td>
                                    <td>
                                        {user.role === 'MANAGER' && user.managedStores && user.managedStores.length > 0 ? (
                                            <div className="d-flex flex-wrap gap-1">
                                                {user.managedStores.map(ms => (
                                                    <Badge key={ms.id} bg="light" text="dark" className="border">
                                                        <FaStore className="me-1"/> {ms.name}
                                                    </Badge>
                                                ))}
                                            </div>
                                        ) : user.store ? (
                                            <Badge bg="light" text="dark" className="border">
                                                <FaStore className="me-1"/> {user.store.name}
                                            </Badge>
                                        ) : <span className="text-muted">-</span>}
                                    </td>
                                    <td className="text-center">
                                        {canManage && (
                                            <div className="d-flex justify-content-center gap-2">
                                                {/* Edit Button */}
                                                <Button 
                                                    variant="outline-primary" size="sm" 
                                                    onClick={() => handleOpenModal(user)} 
                                                    title="Düzəliş et"
                                                >
                                                    <FaEdit/>
                                                </Button>

                                                {/* ✅ Password Change Button */}
                                                <Button 
                                                    variant="warning" size="sm" className="text-dark"
                                                    onClick={() => handleOpenPasswordModal(user)}
                                                    title="Şifrəni Dəyiş"
                                                >
                                                    <FaKey/>
                                                </Button>

                                                {/* Delete Button (Admin özünü silə bilməsin) */}
                                                {user.username !== currentUser.username && (
                                                    <Button 
                                                        variant="outline-danger" size="sm" 
                                                        onClick={() => handleDelete(user.id)}
                                                        title="Sil"
                                                    >
                                                        <FaTrash/>
                                                    </Button>
                                                )}
                                            </div>
                                        )}
                                    </td>
                                </tr>
                            ))
                        ) : (
                            <tr><td colSpan="6" className="text-center text-muted py-4">İşçi tapılmadı.</td></tr>
                        )}
                    </tbody>
                </Table>
            )}

            {/* --- MAIN MODAL (CREATE & EDIT) --- */}
            <Modal show={showModal} onHide={() => setShowModal(false)} centered>
                <Modal.Header closeButton className="bg-primary text-white">
                    <Modal.Title>{editingId ? "İşçini Redaktə Et" : "Yeni İşçi Qeydiyyatı"}</Modal.Title>
                </Modal.Header>
                <Modal.Body>
                    <Form>
                        <Form.Group className="mb-3">
                            <Form.Label>Ad Soyad</Form.Label>
                            <Form.Control 
                                type="text" 
                                placeholder="Məs: Əli Əliyev"
                                value={formData.fullName}
                                onChange={(e) => setFormData({...formData, fullName: e.target.value})}
                                autoFocus
                            />
                        </Form.Group>
                        <Form.Group className="mb-3">
                            <Form.Label>İstifadəçi Adı (Login)</Form.Label>
                            <Form.Control 
                                type="text" 
                                placeholder="user1"
                                value={formData.username}
                                onChange={(e) => setFormData({...formData, username: e.target.value})}
                            />
                        </Form.Group>
                        
                        {!editingId && (
                            <Form.Group className="mb-3">
                                <Form.Label><FaKey className="me-1"/> Şifrə</Form.Label>
                                <Form.Control 
                                    type="password" 
                                    placeholder="Yeni şifrə"
                                    value={formData.password}
                                    onChange={(e) => setFormData({...formData, password: e.target.value})}
                                />
                            </Form.Group>
                        )}
                        
                        <div className="row">
                            <div className="col-md-6">
                                <Form.Group className="mb-3">
                                    <Form.Label>Vəzifə (Rol)</Form.Label>
                                    <Form.Select 
                                        value={formData.role}
                                        onChange={(e) => setFormData({...formData, role: e.target.value})}
                                    >
                                        <option value="SELLER">Satıcı</option>
                                        <option value="MUDUR">Müdür (Mağaza Rəhbəri)</option>
                                        <option value="MANAGER">Menecer</option>
                                        {isSuperAdmin && <option value="ADMIN">Admin</option>}
                                    </Form.Select>
                                </Form.Group>
                            </div>
                            <div className="col-md-6">
                                {isSuperAdmin && formData.role !== 'MANAGER' && (
                                <Form.Group className="mb-3">
                                    <Form.Label>Əsas Mağaza / Filial</Form.Label>
                                    <Form.Select 
                                        value={formData.storeId} 
                                        onChange={(e) => setFormData({ ...formData, storeId: e.target.value })}
                                    >
                                        <option value="">Seçin... (Məcburi deyil)</option>
                                        {stores.map(store => (
                                            <option key={store.id} value={store.id}>
                                                {store.name}
                                            </option>
                                        ))}
                                    </Form.Select>
                                </Form.Group>
                                )}
                                {isSuperAdmin && formData.role === 'MANAGER' && (
                                <Form.Group className="mb-3">
                                    <Form.Label>İdarə Edilən Mağazalar</Form.Label>
                                    <div className="border p-2 rounded" style={{maxHeight: '150px', overflowY: 'auto'}}>
                                        {stores.map(store => (
                                            <Form.Check 
                                                key={store.id}
                                                type="checkbox"
                                                id={`store-${store.id}`}
                                                label={store.name}
                                                checked={formData.managedStoreIds.includes(store.id)}
                                                onChange={(e) => {
                                                    const checked = e.target.checked;
                                                    setFormData(prev => ({
                                                        ...prev,
                                                        managedStoreIds: checked 
                                                            ? [...prev.managedStoreIds, store.id]
                                                            : prev.managedStoreIds.filter(id => id !== store.id)
                                                    }));
                                                }}
                                            />
                                        ))}
                                    </div>
                                    <Form.Text className="text-muted">Menecerin görə biləcəyi filialları seçin.</Form.Text>
                                </Form.Group>
                                )}
                            </div>
                        </div>
                    </Form>
                </Modal.Body>
                <Modal.Footer>
                    <Button variant="secondary" onClick={() => setShowModal(false)}>Bağla</Button>
                    <Button variant="primary" onClick={handleSave}>
                        {editingId ? "Yadda Saxla" : "Yarat"}
                    </Button>
                </Modal.Footer>
            </Modal>

            {/* --- ✅ YENİ: PASSWORD CHANGE MODAL --- */}
            <Modal show={showPasswordModal} onHide={() => setShowPasswordModal(false)} centered>
                <Modal.Header closeButton className="bg-warning">
                    <Modal.Title className="text-dark">Şifrəni Dəyiş: {passwordUser?.fullName}</Modal.Title>
                </Modal.Header>
                <Modal.Body>
                    <Form>
                        <Form.Group>
                            <Form.Label>Yeni Şifrə</Form.Label>
                            <Form.Control 
                                type="text" 
                                placeholder="Yeni şifrəni daxil edin..."
                                value={newUserPassword}
                                onChange={(e) => setNewUserPassword(e.target.value)}
                                autoFocus
                            />
                            <Form.Text className="text-muted">
                                Diqqət: Bu şifrə dərhal aktiv olacaq.
                            </Form.Text>
                        </Form.Group>
                    </Form>
                </Modal.Body>
                <Modal.Footer>
                    <Button variant="secondary" onClick={() => setShowPasswordModal(false)}>Ləğv et</Button>
                    <Button variant="warning" onClick={handlePasswordSave}>Dəyişdir</Button>
                </Modal.Footer>
            </Modal>

        </Container>
    );
};

export default UserPage;
