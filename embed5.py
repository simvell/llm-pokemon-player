from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
import base64
from io import BytesIO

import lpips
import torch
torch.set_num_threads(4)  # Or however many threads you wish to allow

from PIL import Image
import torchvision.transforms as transforms

app = FastAPI()

# Set up the device (using MPS for Mac Silicon if available)
device = torch.device("mps" if torch.backends.mps.is_available() else "cpu")

# Initialize LPIPS with the 'alex' network and move to device; set to evaluation mode.
loss_fn = lpips.LPIPS(net='alex').to(device)
loss_fn.eval()

# Optionally, use half precision for improved performance (if supported)
loss_fn.half()

# Define image transformation: resize and convert to tensor
transform = transforms.Compose([
    transforms.Resize((64, 64)),  # Adjust the size as needed
    transforms.ToTensor(),
])

class ImagePair(BaseModel):
    image1: str  # Base64 encoded image string
    image2: str  # Base64 encoded image string

def decode_image(base64_str: str) -> Image.Image:
    """
    Decode a base64-encoded string into a PIL Image.
    Strips any data URI scheme if present.
    """
    if base64_str.startswith("data:"):
        base64_str = base64_str.split(",")[1]
    try:
        image_data = base64.b64decode(base64_str)
        return Image.open(BytesIO(image_data)).convert("RGB")
    except Exception as e:
        raise ValueError(f"Invalid image data: {e}")

@app.post("/lpips")
async def compute_lpips(image_pair: ImagePair):
    # Decode the base64 image strings
    try:
        img1 = decode_image(image_pair.image1)
        img2 = decode_image(image_pair.image2)
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e))
    
    # Preprocess images and move to the device
    tensor1 = transform(img1).unsqueeze(0).to(device)
    tensor2 = transform(img2).unsqueeze(0).to(device)
    
    # Normalize tensors to [-1, 1] as expected by LPIPS
    tensor1 = 2 * tensor1 - 1
    tensor2 = 2 * tensor2 - 1

    # Convert tensors to half precision if using half (optional)
    tensor1 = tensor1.half()
    tensor2 = tensor2.half()

    # Compute LPIPS distance without tracking gradients
    with torch.no_grad():
        distance = loss_fn(tensor1, tensor2)
    
    return {"lpips_distance": distance.item()}

if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8000)