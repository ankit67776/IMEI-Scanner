"""
Simple Flask backend for testing iPhone Box Scanner app
Install: pip install flask flask-cors
Run: python backend-server.py
"""

from flask import Flask, request, jsonify
from flask_cors import CORS
from datetime import datetime

app = Flask(__name__)
CORS(app)

# In-memory database (for demo purposes)
iphones = []
id_counter = 1

@app.route('/health', methods=['GET'])
def health_check():
    """Health check endpoint"""
    return jsonify({
        'status': 'OK',
        'timestamp': datetime.now().isoformat()
    })

@app.route('/api/iphones', methods=['GET'])
def get_all_iphones():
    """Get all scanned iPhones"""
    print('📱 GET /api/iphones - Retrieving all iPhones')
    return jsonify(iphones)

@app.route('/api/iphones/<string:iphone_id>', methods=['GET'])
def get_iphone(iphone_id):
    """Get single iPhone by ID"""
    iphone = next((item for item in iphones if item['id'] == iphone_id), None)
    
    if iphone:
        print(f'📱 GET /api/iphones/{iphone_id} - Found')
        return jsonify(iphone)
    else:
        print(f'❌ GET /api/iphones/{iphone_id} - Not found')
        return jsonify({'success': False, 'message': 'iPhone not found'}), 404

@app.route('/api/iphones', methods=['POST'])
def upload_iphone():
    """Upload new iPhone scan data"""
    global id_counter
    
    data = request.get_json()
    
    # Add ID and timestamp
    new_iphone = {
        'id': str(id_counter),
        **data,
        'created_at': datetime.now().isoformat()
    }
    id_counter += 1
    
    iphones.append(new_iphone)
    
    print('✅ POST /api/iphones - Data saved:')
    print(f"   Model: {new_iphone.get('model')}")
    print(f"   Capacity: {new_iphone.get('capacity')}")
    print(f"   Color: {new_iphone.get('color')}")
    
    return jsonify({
        'success': True,
        'message': 'iPhone data saved successfully',
        'data': new_iphone
    }), 201

@app.route('/api/iphones/<string:iphone_id>', methods=['DELETE'])
def delete_iphone(iphone_id):
    """Delete iPhone by ID"""
    global iphones
    
    iphone = next((item for item in iphones if item['id'] == iphone_id), None)
    
    if iphone:
        iphones = [item for item in iphones if item['id'] != iphone_id]
        print(f"🗑️  DELETE /api/iphones/{iphone_id} - Deleted: {iphone.get('model')}")
        return jsonify({'success': True, 'message': 'iPhone deleted successfully'})
    else:
        print(f'❌ DELETE /api/iphones/{iphone_id} - Not found')
        return jsonify({'success': False, 'message': 'iPhone not found'}), 404

if __name__ == '__main__':
    print('╔════════════════════════════════════════╗')
    print('║   iPhone Box Scanner API Server       ║')
    print('║          (Python/Flask)                ║')
    print('╚════════════════════════════════════════╝')
    print('\n🚀 Server running on http://localhost:3000')
    print('\n📡 API Endpoints:')
    print('   GET    /api/iphones      - Get all iPhones')
    print('   GET    /api/iphones/:id  - Get single iPhone')
    print('   POST   /api/iphones      - Upload new iPhone')
    print('   DELETE /api/iphones/:id  - Delete iPhone')
    print('\n💡 Test with curl:')
    print('   curl -X POST http://localhost:3000/api/iphones \\')
    print('     -H "Content-Type: application/json" \\')
    print('     -d \'{"model":"iPhone 15 Pro","capacity":"256GB","color":"Blue"}\'')
    print('\n')
    
    app.run(host='0.0.0.0', port=3000, debug=True)
