package com.dteontometadataservice.ontology.dao.index;

import com.huawei.bsp.remoteservice.exception.ServiceException;
import java.util.List;

public interface IOpenSearchIndexDao<T> {
    String getType();
    String getIndexName(String version);
    String getAlias();
    void createIndex() throws ServiceException;
    boolean isConnected();
    boolean createVersionIndex(String version) throws ServiceException;
    int bulkInsertDocuments(String version, List<T> documents) throws ServiceException;
    List<T> queryAllDocuments() throws ServiceException;
    long getDocumentCount(String version) throws ServiceException;
    String getActiveVersion() throws ServiceException;
}
