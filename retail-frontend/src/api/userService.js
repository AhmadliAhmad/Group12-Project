import axios from './axiosConfig';

// Helper: Token-i hər sorğuya əlavə etmək üçün
const getHeaders = () => {
    return {
        headers: { Authorization: `Bearer ${localStorage.getItem('token')}` }
    };
};

// 1. Bütün istifadəçiləri gətir (Admin üçün)
export const getAllUsers = async () => {
    const response = await axios.get('/users', getHeaders());
    return response.data;
};

// 2. Yeni işçi yaratmaq (Qeydiyyat)
export const registerUser = async (userData) => {
    // Backend-də endpoint '/auth/register' olduğuna əmin olun
    const response = await axios.post('/auth/register', userData, getHeaders());
    return response.data;
};

// 3. İstifadəçini yenilə (Edit)
export const updateUser = async (id, userData) => {
    const response = await axios.put(`/users/${id}`, userData, getHeaders());
    return response.data;
};

// 4. İstifadəçini sil
export const deleteUser = async (id) => {
    await axios.delete(`/users/${id}`, getHeaders());
};

// 5. Hazırkı mağazanın işçilərini gətir
export const getUsersByStore = async () => {
    try {
        // Backend-də bu endpoint varsa, mağazaya aid işçiləri gətirir
        const response = await axios.get('/users/store-users', getHeaders());
        return response.data;
    } catch (error) {
        console.warn("Mağaza işçiləri gətirilə bilmədi, bütün istifadəçilər yoxlanılır...");
        // Fallback: Əgər xüsusi endpoint yoxdursa, hamısını gətir
        const response = await axios.get('/users', getHeaders());
        return response.data;
    }
};

// ✅ 6. YENİ ƏLAVƏ: Şifrəni dəyişmək (Admin üçün)
// Bu funksiya UserPage.jsx faylında istifadə olunur
export const changeUserPassword = async (userId, newPassword) => {
    const response = await axios.put(
        `/users/${userId}/change-password`,
        { newPassword }, // Body hissəsi
        getHeaders()     // Header hissəsi
    );
    return response.data;
};