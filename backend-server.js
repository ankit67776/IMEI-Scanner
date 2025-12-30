// Simple Express.js backend for testing
// Install: npm install express cors body-parser
// Run: node backend-server.js

const express = require('express');
const cors = require('cors');
const bodyParser = require('body-parser');

const app = express();
const PORT = 3000;

// Middleware
app.use(cors());
app.use(bodyParser.json());

// In-memory database (for demo purposes)
let iphones = [];
let idCounter = 1;

// Routes

// Get all iPhones
app.get('/api/iphones', (req, res) => {
    console.log('📱 GET /api/iphones - Retrieving all iPhones');
    res.json(iphones);
});

// Get single iPhone by ID
app.get('/api/iphones/:id', (req, res) => {
    const id = req.params.id;
    const iphone = iphones.find(item => item.id === id);
    
    if (iphone) {
        console.log(`📱 GET /api/iphones/${id} - Found`);
        res.json(iphone);
    } else {
        console.log(`❌ GET /api/iphones/${id} - Not found`);
        res.status(404).json({ success: false, message: 'iPhone not found' });
    }
});

// Upload new iPhone data
app.post('/api/iphones', (req, res) => {
    const data = req.body;
    
    // Add ID and timestamp
    const newIPhone = {
        id: String(idCounter++),
        ...data,
        created_at: new Date().toISOString()
    };
    
    iphones.push(newIPhone);
    
    console.log('✅ POST /api/iphones - Data saved:');
    console.log(JSON.stringify(newIPhone, null, 2));
    
    res.status(201).json({
        success: true,
        message: 'iPhone data saved successfully',
        data: newIPhone
    });
});

// Delete iPhone by ID
app.delete('/api/iphones/:id', (req, res) => {
    const id = req.params.id;
    const index = iphones.findIndex(item => item.id === id);
    
    if (index !== -1) {
        const deleted = iphones.splice(index, 1)[0];
        console.log(`🗑️  DELETE /api/iphones/${id} - Deleted:`, deleted.model);
        res.json({ success: true, message: 'iPhone deleted successfully' });
    } else {
        console.log(`❌ DELETE /api/iphones/${id} - Not found`);
        res.status(404).json({ success: false, message: 'iPhone not found' });
    }
});

// Health check
app.get('/health', (req, res) => {
    res.json({ status: 'OK', timestamp: new Date().toISOString() });
});

// Start server
app.listen(PORT, () => {
    console.log('╔════════════════════════════════════════╗');
    console.log('║   iPhone Box Scanner API Server       ║');
    console.log('╚════════════════════════════════════════╝');
    console.log(`\n🚀 Server running on http://localhost:${PORT}`);
    console.log(`\n📡 API Endpoints:`);
    console.log(`   GET    /api/iphones      - Get all iPhones`);
    console.log(`   GET    /api/iphones/:id  - Get single iPhone`);
    console.log(`   POST   /api/iphones      - Upload new iPhone`);
    console.log(`   DELETE /api/iphones/:id  - Delete iPhone`);
    console.log(`\n💡 Test with curl:`);
    console.log(`   curl -X POST http://localhost:${PORT}/api/iphones \\`);
    console.log(`     -H "Content-Type: application/json" \\`);
    console.log(`     -d '{"model":"iPhone 15 Pro","capacity":"256GB","color":"Blue"}'`);
    console.log('\n');
});

// Graceful shutdown
process.on('SIGINT', () => {
    console.log('\n\n👋 Shutting down gracefully...');
    console.log(`📊 Total iPhones scanned: ${iphones.length}`);
    process.exit(0);
});
