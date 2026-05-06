import { useState, useEffect } from 'react';

import api from '../api';
import Uploader from './Uploader';
import Chat from './Chat';
import { LogOut, FileText, Video, Music } from 'lucide-react';

export default function Dashboard() {
  const [files, setFiles] = useState([]);
  const [selectedFile, setSelectedFile] = useState(null);


  const fetchFiles = async () => {
    try {
      const res = await api.get('/media');
      setFiles(res.data);
    } catch (err) {

      if (err.response?.status === 401) handleLogout();
    }
  };

  useEffect(() => {
    fetchFiles();
  }, []);

  const handleLogout = () => {
    localStorage.removeItem('token');
    window.location.href = '/login';
  };

  const getIcon = (type) => {
    if (type === 'PDF') return <FileText className="w-5 h-5 text-red-500" />;
    if (type === 'VIDEO') return <Video className="w-5 h-5 text-blue-500" />;
    if (type === 'AUDIO') return <Music className="w-5 h-5 text-yellow-500" />;
    return <FileText className="w-5 h-5" />;
  };

  const handleUploadSuccess = (newFile) => {
    fetchFiles();
    if (newFile) {
      setSelectedFile(newFile);
    }
  };

  return (
    <div className="flex h-screen bg-slate-50">
      {/* Sidebar */}
      <div className="w-80 bg-white border-r flex flex-col">
        <div className="p-4 border-b flex justify-between items-center bg-indigo-600 text-white">
          <h1 className="text-xl font-bold">AI Q&A Hub</h1>
          <button onClick={handleLogout} className="p-1 hover:bg-indigo-700 rounded"><LogOut className="w-5 h-5"/></button>
        </div>
        
        <div className="p-4 border-b">
          <Uploader onUploadSuccess={handleUploadSuccess} />
        </div>

        <div className="flex-1 overflow-y-auto p-2">
          <h2 className="text-xs font-semibold text-gray-500 uppercase tracking-wider mb-3 px-2">Your Files</h2>
          {files.map(file => (
            <div 
              key={file.id} 
              onClick={() => setSelectedFile(file)}
              className={`p-3 mb-2 rounded-lg cursor-pointer flex items-center space-x-3 transition ${selectedFile?.id === file.id ? 'bg-indigo-50 border-indigo-200 border' : 'hover:bg-slate-100 border border-transparent'}`}
            >
              {getIcon(file.fileType)}
              <div className="flex-1 min-w-0">
                <p className="text-sm font-medium text-gray-900 truncate">{file.filename}</p>
                <p className="text-xs text-gray-500">{new Date(file.uploadDate).toLocaleDateString()}</p>
              </div>
            </div>
          ))}
          {files.length === 0 && (
            <p className="text-sm text-gray-500 text-center mt-10">No files uploaded yet.</p>
          )}
        </div>
      </div>

      {/* Main Content */}
      <div className="flex-1 flex flex-col overflow-hidden">
        {selectedFile ? (
          <div className="flex-1 flex flex-col h-full">
            <div className="p-6 bg-white border-b shadow-sm">
              <h2 className="text-2xl font-bold flex items-center gap-3">
                {getIcon(selectedFile.fileType)} {selectedFile.filename}
              </h2>
              {selectedFile.summary && (
                <div className="mt-4 p-4 bg-slate-50 rounded-lg border border-slate-200">
                  <h3 className="text-sm font-bold text-slate-700 mb-2 uppercase tracking-wide">AI Summary</h3>
                  <p className="text-slate-600 text-sm">{selectedFile.summary}</p>
                </div>
              )}
            </div>
            
            <div className="flex-1 overflow-hidden">
               <Chat file={selectedFile} />
            </div>
          </div>
        ) : (
          <div className="flex-1 flex items-center justify-center bg-slate-50">
            <div className="text-center">
              <div className="bg-indigo-100 p-4 rounded-full inline-block mb-4">
                <FileText className="w-12 h-12 text-indigo-600" />
              </div>
              <h2 className="text-2xl font-bold text-gray-700">Select a file to begin</h2>
              <p className="text-gray-500 mt-2">Upload a document, audio, or video and ask AI about it.</p>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
