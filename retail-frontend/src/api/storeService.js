import axios from "./axiosConfig";

const API_URL = "/stores";

// 1. Bütün mağazaları gətir
export const getAllStores = async () => {
  try {
    const response = await axios.get(API_URL);
    if (response.data && Array.isArray(response.data)) {
      return response.data;
    } else if (
      response.data &&
      response.data.data &&
      Array.isArray(response.data.data)
    ) {
      return response.data.data;
    }
    return [];
  } catch (error) {
    console.error("Mağazaları çəkərkən xəta:", error);
    return [];
  }
};

// 2. Yeni mağaza yarat
export const createStore = async (storeData) => {
  const response = await axios.post(API_URL, storeData);
  return response.data;
};

// 3. Mağazanı Yenilə (Edit)
export const updateStore = async (id, storeData) => {
  const response = await axios.put(`${API_URL}/${id}`, storeData);
  return response.data;
};

// 4. Mağazanı Sil (Delete)
export const deleteStore = async (id) => {
  const response = await axios.delete(`${API_URL}/${id}`);
  return response.data;
};
