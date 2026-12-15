import React, { createContext, useState, useContext } from 'react';

const StoreContext = createContext();

export const useStore = () => useContext(StoreContext);

export const StoreProvider = ({ children }) => {
    // Başlanğıcda 'all' (bütün filiallar) və ya null ola bilər
    const [selectedStoreId, setSelectedStoreId] = useState(null); 

    const value = {
        selectedStoreId,
        setSelectedStoreId
    };

    return (
        <StoreContext.Provider value={value}>
            {children}
        </StoreContext.Provider>
    );
};