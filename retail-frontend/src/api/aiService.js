import axios from './axiosConfig';

// Backend: @RequestMapping("/api/ai")
const API_URL = "/ai";

// AI sifariş tövsiyəsi (filial üzrə). Cavab: { source, fallbackReason, model, latencyMs, items, checkErrors, ... }
export const getReorderSuggestions = async (storeId = null) => {
    const params = storeId ? { storeId } : {};
    const response = await axios.get(`${API_URL}/reorder-suggestions`, { params });
    return response.data;
};

// AI qoşulubmu? { aiEnabled: true/false }
export const getAiStatus = async () => {
    const response = await axios.get(`${API_URL}/status`);
    return response.data;
};
