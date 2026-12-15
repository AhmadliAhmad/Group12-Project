import axios from 'axios';

// DÜZƏLİŞ: Sabit URL əvəzinə process.env istifadə edirik
// Əgər .env faylında ünvan varsa onu götürür, yoxdursa localhost-u (test üçün) saxlayır.
const API_URL = process.env.REACT_APP_API_BASE_URL || 'http://localhost:8080/api';

console.log("🚀 Hazırkı API Ünvanı:", API_URL); // Bunu konsolda görmək üçün əlavə etdim

const axiosInstance = axios.create({
    baseURL: API_URL,
    headers: {
        'Content-Type': 'application/json'
    }
});

// Hər sorğudan əvvəl Tokeni əlavə edirik
axiosInstance.interceptors.request.use(
    (config) => {
        const token = sessionStorage.getItem("token");
        if (token) {
            config.headers['Authorization'] = `Bearer ${token}`;
        }
        return config;
    },
    (error) => {
        return Promise.reject(error);
    }
);

// Cavabları və Xətaları idarə edirik
axiosInstance.interceptors.response.use(
    (response) => response,
    (error) => {
        if (error.response) {
            // 403: İcazə yoxdur
            if (error.response.status === 403) {
                console.error("⛔ 403 Xətası: İcazə rədd edildi.");
            }
            
            // 401: Tanınmadı (Sessiya bitib)
            if (error.response.status === 401) {
                console.error("⛔ 401 Xətası: Sessiya bitib.");
                // İstəsəniz burda logout məntiqini aça bilərsiniz
                // sessionStorage.clear();
                // window.location.href = '/login';
            }
        }
        return Promise.reject(error);
    }
);

export default axiosInstance;
