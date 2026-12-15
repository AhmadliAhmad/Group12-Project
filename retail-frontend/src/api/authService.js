import axios from './axiosConfig'; // Config-i çağırırıq

const API_URL = "/auth";

// 1. GİRİŞ (LOGIN)
export const loginUser = async (credentials) => {
    const response = await axios.post(`${API_URL}/login`, credentials);
    
    if (response.data.token) {
        // Token və məlumatları sessiyada saxlayırıq
        sessionStorage.setItem("token", response.data.token);
        sessionStorage.setItem("role", response.data.role);
        sessionStorage.setItem("fullName", response.data.fullName);
        if (response.data.storeId) {
            sessionStorage.setItem("storeId", response.data.storeId);
        }
        if (response.data.storeName) {
            sessionStorage.setItem("storeName", response.data.storeName);
        }
        if (response.data.managedStoreIds) {
            sessionStorage.setItem("managedStoreIds", JSON.stringify(response.data.managedStoreIds));
        }
    }
    return response.data;
};

// 2. YENİ İŞÇİ YARAT
export const registerUser = async (userData) => {
    const response = await axios.post(`${API_URL}/register`, userData);
    return response.data;
};

// 3. ÇIXIŞ (LOGOUT)
export const logoutUser = () => {
    sessionStorage.removeItem("token");
    sessionStorage.removeItem("role");
    sessionStorage.removeItem("fullName");
    sessionStorage.removeItem("storeId");
    sessionStorage.removeItem("storeName");
    sessionStorage.removeItem("managedStoreIds");
    window.location.href = "/login"; 
};

// 4. İNDİKİ İSTİFADƏÇİNİ GƏTİR
export const getCurrentUser = () => {
    return {
        token: sessionStorage.getItem("token"),
        role: sessionStorage.getItem("role"),
        fullName: sessionStorage.getItem("fullName"),
        storeId: sessionStorage.getItem("storeId"),
        storeName: sessionStorage.getItem("storeName"),
        managedStoreIds: sessionStorage.getItem("managedStoreIds") ? JSON.parse(sessionStorage.getItem("managedStoreIds")) : []
    };
};

// ✅ 5. HELPER: TOKEN HEADER (Bu funksiya çatışmırdı)
export const getAuthHeader = () => {
    const token = sessionStorage.getItem("token");
    if (token) {
        return { Authorization: `Bearer ${token}` };
    } else {
        return {};
    }
};

// 6. ŞİFRƏNİ DƏYİŞ
export const changeUserPassword = async (userId, newPassword) => {
    const response = await axios.put(
        `${API_URL}/${userId}/change-password`,
        { newPassword }, // Body
        { headers: getAuthHeader() } // Header (Token) - Artıq xəta verməyəcək
    );
    return response.data;
};

// Default export (əgər bəzi fayllarda 'import authService' kimi işlədirsizsə)
const authService = {
    loginUser,
    registerUser,
    logoutUser,
    getCurrentUser,
    getAuthHeader,
    changeUserPassword
};

export default authService;